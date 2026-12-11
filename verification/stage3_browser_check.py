"""Optional browser verification using Playwright + Chromium, not app dependencies.
Loads actual static files and supplies scripted fetch responses.
This checks the UI contract, not the Spring Boot controller or game logic.
"""
from pathlib import Path
import base64
import os
from playwright.sync_api import sync_playwright, expect

ROOT = Path(__file__).resolve().parents[1]
STATIC = ROOT / 'src/main/resources/static'
CARDS = ['GREEN_PUMP', 'BLUE_PLOW', 'RED_BUGGY', 'YELLOW_BUCKET']
NAMES = ['Alice', 'Benjamin', 'Cara', 'David']

def snapshot(names, rows, status='ACTIVE', winners=None, deck=None):
    return dict(players=[dict(id=i+1, name=n, card=c) for i, (n,c) in enumerate(zip(names, deck or CARDS))],
                rounds=[dict(number=i+1,scores={str(j+1):v for j,v in enumerate(row)}) for i,row in enumerate(rows)],
                totals={str(j+1):sum(r[j] for r in rows) for j in range(len(names))}, status=status,
                winnerIds=winners or [])

def entries(values):
    return {'scores':[{'playerId':i+1,'score':v} for i,v in enumerate(values)]}

def check(condition, text):
    assert condition, text
    print('PASS:', text)

def run():
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=os.environ.get('CHROMIUM_PATH', '/usr/bin/chromium'), args=['--no-sandbox'])
        page = browser.new_page(viewport={'width':390,'height':844})
        errors=[]; calls=[]; pending=[]
        page.on('pageerror', lambda e: errors.append(str(e)))
        def mock_api(method, suffix, body):
            actual=(method,suffix,body)
            calls.append(actual)
            if not pending:
                errors.append('Unexpected request '+str(actual))
                return {'status':500,'data':{'message':'Unexpected request'}}
            expected, status, data = pending.pop(0)
            if actual != expected: errors.append(f'Expected {expected!r}, got {actual!r}')
            return {'status':status,'data':data}
        page.expose_function('mockApi',mock_api)
        mock_fetch = '''window.fetch = async (url, options) => {
            const reply = await window.mockApi(options.method, url.slice('/api/game'.length), options.body ? JSON.parse(options.body) : null);
            return new Response(typeof reply.data === 'string' ? reply.data : JSON.stringify(reply.data), {status:reply.status, headers:{'Content-Type':typeof reply.data === 'string' ? 'text/plain' : 'application/json'}});
        };'''
        # Inline actual static assets in an about:blank document for offline testing.
        html = (STATIC/'index.html').read_text().replace('<link rel="stylesheet" href="style.css">', '<style>'+ (STATIC/'style.css').read_text() +'</style>').replace('<script src="app.js" defer></script>', '')
        images = {p.stem:'data:image/svg+xml;base64,'+base64.b64encode(p.read_bytes()).decode() for p in (STATIC/'icons').glob('*.svg')}
        js = (STATIC/'app.js').read_text().replace('`icons/${card.file}.svg`', 'window.testImages[card.file]')
        def load():
            page.set_content(html)
            page.evaluate("() => {" + mock_fetch + "}")
            page.evaluate('(images) => window.testImages=images', images)
            # Wrap script so its lexical declarations are fresh on each load.
            page.add_script_tag(content='(() => {\n'+js+'\n})();')
        def queue(method,suffix,body,status,data): pending.append(((method,suffix,body),status,data))
        def fill_scores(values):
            for field,value in zip(page.locator('.score-input').all(),values): field.fill(str(value))
        def add(values, rows, status='ACTIVE', winners=None):
            page.locator('#add-round').click(); fill_scores(values)
            queue('POST','/rounds',entries(values),200,snapshot(NAMES,rows,status,winners))
            page.locator('#save-round').click(); expect(page.locator('#save-round')).to_be_hidden()
        queue('GET','',None,404,{'message':'No game'})
        load(); expect(page.locator('#setup')).to_be_visible()
        page.locator('#player-count').select_option('4')
        for i,name in enumerate(NAMES):
            page.locator(f'#name-{i}').fill(name)
            page.locator(f'label:has(input[name="card-{i}"][value="{CARDS[i]}"]) .card-face').click()
            if i<3: expect(page.locator(f'input[name="card-{i+1}"][value="{CARDS[i]}"]')).to_be_disabled()
        check(page.locator('.card-choice input:checked').count()==4,'Unique card choices and four-player setup')
        page.screenshot(path=str(ROOT/'verification/setup-phone.png'),full_page=True)
        queue('POST','',{'names':NAMES,'cards':CARDS},201,snapshot(NAMES,[]))
        page.get_by_role('button',name='Start game').click(); expect(page.locator('#scoreboard')).to_be_visible()
        check(page.locator('.crown').count()==0 and page.locator('tfoot td').all_text_contents()==['0','0','0','0',''],'Zero totals and empty crown row')
        page.locator('#add-round').click(); fill_scores([15,-4,'2.5',0]); n=len(calls)
        page.locator('#save-round').click(); expect(page.locator('#error')).to_be_visible()
        check(len(calls)==n,'Invalid fractional input rejected before request')
        page.locator('#cancel-round').click(); expect(page.locator('.score-input')).to_have_count(0)
        rows=[[15,-4,12,8],[20,10,18,0],[17,15,22,28]]
        for i,row in enumerate(rows): add(row,rows[:i+1])
        check(page.locator('.crown').count()==2 and page.locator('tfoot td').all_text_contents()==['52','21','52','36',''],'Signed scores, cumulative totals and tied leaders')
        page.screenshot(path=str(ROOT/'verification/scoreboard-phone.png'),full_page=True)
        page.locator('button[aria-label="Edit round 1"]').click(); expect(page.locator('.score-input').first).to_have_value('15')
        fill_scores([10,-4,12,8]); changed=[[10,-4,12,8],*rows[1:]]
        queue('PUT','/rounds/1',entries(changed[0]),200,snapshot(NAMES,changed))
        page.locator('#save-round').click(); expect(page.locator('#save-round')).to_be_hidden()
        check(page.locator('.crown').count()==1 and page.locator('tfoot td').first.inner_text()=='47','Earlier-round edit updates displayed leader')
        page.once('dialog',lambda d:d.accept()); queue('DELETE','/rounds/2',None,200,snapshot(NAMES,[changed[0],changed[2]]))
        page.get_by_role('button',name='Delete round 2').click(); expect(page.locator('tbody tr')).to_have_count(2)
        check(page.locator('tbody th').all_text_contents()==['1','2'],'Earlier-round deletion and renumbering')
        remaining=[changed[0],changed[2]]; winning=[53,0,46,0]
        add(winning,[*remaining,winning],'COMPLETED',[1,3])
        expect(page.locator('#status')).to_have_text('Alice, Cara win!'); expect(page.locator('#add-round')).to_be_hidden()
        check(page.locator('.crown').count()==2,'Completed tied game disables add and displays winners')
        page.get_by_role('button',name='Edit round 3').click(); fill_scores([0,0,0,0]); queue('PUT','/rounds/3',entries([0,0,0,0]),200,snapshot(NAMES,[*remaining,[0,0,0,0]]))
        page.locator('#save-round').click(); expect(page.locator('#add-round')).to_be_visible()
        check(page.locator('#status').inner_text()=='Game in progress','Correction reopens completed game')
        page.locator('#add-round').click(); fill_scores([1,2,3,4]); queue('POST','/rounds',entries([1,2,3,4]),409,{'message':'Game changed; request rejected.'})
        page.locator('#save-round').click(); expect(page.locator('#error')).to_have_text('Game changed; request rejected.')
        check(page.locator('.score-input').first.input_value()=='1','Server error preserves editable scores')
        page.locator('#cancel-round').click(); page.locator('#new-game').click(); expect(page.locator('#setup')).to_be_visible(); page.locator('#cancel-setup').click(); expect(page.locator('#scoreboard')).to_be_visible()
        check(not pending and not errors,'Expected API methods and payloads; no browser JavaScript errors')
        # Reload snapshots for all player counts and widths; use long names to test truncation.
        for count in [2,3,4]:
            names=['Alice','Benjamin Alexander Verylongname','Cara','David'][:count]
            data=snapshot(names,[[52,21,52,36][:count]])
            queue('GET','',None,200,data); load(); expect(page.locator('#scoreboard')).to_be_visible()
            for width in [320,360,375,390,414,768,1024]:
                page.set_viewport_size({'width':width,'height':844})
                metrics=page.evaluate('''() => {
                    const wrap=document.querySelector('.table-wrap');
                    return { page:document.documentElement.scrollWidth<=innerWidth,
                      table:wrap.scrollWidth<=wrap.clientWidth+1,
                      single:[...document.querySelectorAll('.player-name')].every(n=>getComputedStyle(n).whiteSpace==='nowrap' && n.clientHeight<=20),
                      crowns:[...document.querySelectorAll('.crown')].every(c=>{let a=c.getBoundingClientRect(), b=c.parentElement.getBoundingClientRect();return Math.abs(a.x+a.width/2-b.x-b.width/2)<1;})};
                }''')
                assert all(metrics.values()),(count,width,metrics)
                page.locator('#add-round').click(); fill_scores([1]*count)
                assert page.evaluate('''() => {let w=document.querySelector('.table-wrap');return w.scrollWidth<=w.clientWidth+1 && [...document.querySelectorAll('.score-input')].every(i=>i.getBoundingClientRect().width>20)}'''),(count,width,'inputs')
                page.locator('#cancel-round').click()
            check(True,f'{count} players: seven viewport widths (320-1024 px), single-line names, centered crowns and inline inputs')
        page.set_viewport_size({'width':320,'height':844})
        queue('GET','',None,200,snapshot(NAMES,[[2147483647,-2147483648,0,0]],'COMPLETED',[1])); load(); expect(page.locator('#scoreboard')).to_be_visible()
        check(page.evaluate('''() => {let w=document.querySelector('.table-wrap');return w.scrollWidth>w.clientWidth && document.documentElement.scrollWidth<=innerWidth}'''),'Extreme scores use table-only horizontal scrolling')
        # A large score can be cancelled out by a later round, so totals alone do not
        # reveal the width needed when editing the first round.
        queue('GET','',None,200,snapshot(NAMES,[[-2147483648,0,0,0],[2147483647,0,0,0]]))
        load(); expect(page.locator('#scoreboard')).to_be_visible()
        before = page.locator('#scores').evaluate('(t) => t.getBoundingClientRect().width')
        page.get_by_role('button',name='Edit round 1').click()
        after = page.locator('#scores').evaluate('(t) => t.getBoundingClientRect().width')
        check(before == after and page.locator('.score-input').first.input_value()=='-2147483648','Large-score edit preserves table width and value')
        page.locator('#cancel-round').click()
        page.locator('#add-round').click(); fill_scores([1,2,3,4]); queue('POST','/rounds',entries([1,2,3,4]),502,'Bad gateway')
        page.locator('#save-round').click(); expect(page.locator('#error')).to_have_text('Invalid server response (502).')
        check(page.locator('.score-input').first.input_value()=='1','Non-JSON server error is readable and preserves inputs')
        page.locator('#cancel-round').click()
        queue('GET','',None,404,'Not found'); load(); expect(page.locator('#error')).to_have_text('Unable to load game. Refresh the page to try again.')
        check(page.locator('#setup').is_hidden(),'Non-JSON 404 is not mistaken for a missing game')
        check(not pending and not errors,'All scripted requests matched; no browser JavaScript errors')
        browser.close()

if __name__=='__main__': run()
