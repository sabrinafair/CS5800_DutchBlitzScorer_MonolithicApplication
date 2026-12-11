'use strict';

const API = '/api/game';
const cards = [
  { id: 'GREEN_PUMP', label: 'Green pump', file: 'green-pump' },
  { id: 'BLUE_PLOW', label: 'Blue plow', file: 'blue-plow' },
  { id: 'RED_BUGGY', label: 'Red buggy', file: 'red-buggy' },
  { id: 'YELLOW_BUCKET', label: 'Yellow bucket', file: 'yellow-bucket' }
];
const paths = {
  crown: 'm3 6 5 5 4-7 4 7 5-5-3 12H6L3 6Z M6 21h12',
  edit: 'm14 5 5 5M4 20l5-1L21 7l-5-5L4 14z',
  delete: 'M3 6h18M9 6V3h6v3M6 6l1 15h10l1-15M10 10v7m4-7v7'
};
const $ = id => document.getElementById(id);
let game = null;
let editing = null; // null, 'new', or the round number
let busy = false;

function element(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function icon(kind) {
  const ns = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(ns, 'svg');
  svg.setAttribute('viewBox', '0 0 24 24');
  svg.setAttribute('fill', 'none');
  svg.setAttribute('stroke', 'currentColor');
  svg.setAttribute('stroke-width', '1.7');
  svg.setAttribute('stroke-linecap', 'round');
  svg.setAttribute('stroke-linejoin', 'round');
  svg.setAttribute('aria-hidden', 'true');
  const path = document.createElementNS(ns, 'path');
  path.setAttribute('d', paths[kind]);
  svg.append(path);
  return svg;
}

function cardImage(cardId) {
  const card = cards.find(c => c.id === cardId);
  const img = element('img', 'card-symbol');
  img.src = `icons/${card.file}.svg`;
  img.alt = card.label;
  return img;
}

function error(message = '') {
  $('error').textContent = message;
  $('error').hidden = !message;
}

async function request(method, suffix = '', body) {
  const options = { method, headers: { Accept: 'application/json' } };
  if (body !== undefined) {
    options.headers['Content-Type'] = 'application/json';
    options.body = JSON.stringify(body);
  }
  const response = await fetch(API + suffix, options);
  // Error responses from a proxy or server may not contain JSON. Show the HTTP status,
  // but do not mistake a non-JSON 404 for the API's no-game response.
  let data;
  try { data = await response.json(); }
  catch {
    const problem = new Error(`Invalid server response (${response.status}).`);
    throw problem;
  }
  if (!response.ok) {
    const problem = new Error(data?.message || `Request failed (${response.status}).`);
    problem.status = response.status;
    throw problem;
  }
  return data;
}

// A single pending mutation prevents double-clicks from recording duplicate rounds.
async function mutate(method, suffix, body) {
  if (busy) return;
  busy = true;
  error();
  const controls = [...document.querySelectorAll('button:not(:disabled), input:not(:disabled), select:not(:disabled)')];
  controls.forEach(control => control.disabled = true);
  try {
    game = await request(method, suffix, body);
    editing = null;
    showScoreboard();
  } catch (problem) {
    error(problem.message || 'Unable to contact the game server.');
  } finally {
    busy = false;
    controls.forEach(control => { if (control.isConnected) control.disabled = false; });
    if (!$('setup').hidden) updateCardChoices();
    if (!$('scoreboard').hidden) updateRoundButtons();
  }
}

function updateCardChoices() {
  const selected = [...$('players').querySelectorAll('input[type=radio]:checked')];

  $('players').querySelectorAll('input[type=radio]').forEach(input => {
    input.disabled = selected.some(other =>
        other.name !== input.name && other.value === input.value
    );

    // Track selection to allow deselection.
    input.dataset.selected = String(input.checked);
  });
}

function renderSetupPlayers() {
  // Preserve existing setup inputs if the user changes the player count.
  const previous = [...$('players').querySelectorAll('fieldset')].map(field => ({
    name: field.querySelector('.name-input').value,
    card: field.querySelector('input:checked')?.value
  }));
  $('players').replaceChildren();
  for (let i = 0; i < Number($('player-count').value); i++) {
    const field = element('fieldset', 'player-setup');
    field.append(element('legend', '', `Player ${i + 1}`));
    const label = element('label', '', 'Name');
    label.htmlFor = `name-${i}`;
    const input = element('input', 'name-input');
    input.id = label.htmlFor;
    input.required = true;
    input.autocomplete = 'off';
    input.value = previous[i]?.name || '';

    field.append(label, input, element('div', '', 'Choose a card'));
    const options = element('div', 'card-options');
    for (const card of cards) {
      const choice = element('label', 'card-choice');
      const radio = element('input');
      radio.type = 'radio';
      radio.name = `card-${i}`;
      radio.value = card.id;
      radio.required = true;
      radio.checked = previous[i]?.card === card.id;
      radio.addEventListener('click', () => {
        if (radio.dataset.selected === 'true') {
          radio.checked = false;
        }
        updateCardChoices();
      });
      const face = element('span', 'card-face');
      const img = cardImage(card.id);
      img.alt = '';
      face.append(img, element('span', '', card.label));
      choice.append(radio, face);
      options.append(choice);
    }
    field.append(options);
    $('players').append(field);
  }
  updateCardChoices();
}

function showSetup() {
  error();
  editing = null;
  $('scoreboard').hidden = true;
  $('setup').hidden = false;
  $('cancel-setup').hidden = !game;
  $('players').replaceChildren();
  $('player-count').value = '2';
  renderSetupPlayers();
}

function cell(row, tag, text) {
  const node = element(tag, '', text);
  row.append(node);
  return node;
}

function rowButton(kind, number, action) {
  const button = element('button', 'icon-button');
  button.type = 'button';
  const label = `${kind === 'edit' ? 'Edit' : 'Delete'} round ${number}`;
  button.setAttribute('aria-label', label);
  button.title = label;
  button.append(icon(kind));
  button.addEventListener('click', action);
  button.disabled = editing !== null;
  return button;
}

function appendRound(tbody, number, scores, isEditing) {
  const row = element('tr', isEditing ? 'editing' : '');
  const heading = cell(row, 'th', String(number));
  heading.scope = 'row';
  for (const player of game.players) {
    const td = cell(row, 'td');
    if (isEditing) {
      const input = element('input', 'score-input');
      // Text input accepts negative integers on phone keyboards, unlike digit-only inputmode.
      input.type = 'text';
      input.autocomplete = 'off';
      input.dataset.playerId = player.id;
      input.setAttribute('aria-label', `Score for ${player.name} (${cards.find(c => c.id === player.card).label})`);
      input.value = scores ? scores[player.id] : '';
      td.append(input);
    } else td.textContent = scores[player.id];
  }
  const actions = cell(row, 'td');
  if (!isEditing) {
    const group = element('span', 'actions');
    group.append(rowButton('edit', number, () => beginEdit(number)),
      rowButton('delete', number, () => {
        if (confirm(`Delete round ${number}?`)) mutate('DELETE', `/rounds/${number}`);
      }));
    actions.append(group);
  }
  tbody.append(row);
}

function updateRoundButtons() {
  $('add-round').hidden = editing !== null || game.status === 'COMPLETED';
  $('save-round').hidden = editing === null;
  $('cancel-round').hidden = editing === null;
  $('new-game').disabled = editing !== null || busy;
}

function showScoreboard() {
  $('setup').hidden = true;
  $('scoreboard').hidden = false;
  const winners = game.players.filter(player => game.winnerIds.includes(player.id));
  $('status').textContent = game.status === 'COMPLETED'
    ? `${winners.map(p => p.name).join(', ')} ${winners.length === 1 ? 'wins' : 'win'}!` : 'Game in progress';
  const table = $('scores');
  table.replaceChildren();
  const colgroup = element('colgroup');
  colgroup.append(element('col', 'round-col'));
  game.players.forEach(() => colgroup.append(element('col', 'player-col')));
  colgroup.append(element('col', 'action-col'));
  table.append(colgroup);
  const thead = element('thead');
  const leaders = element('tr', 'leader-row');
  cell(leaders, 'td').append(element('span', 'sr-only', 'Current leaders'));
  const highest = Math.max(...game.players.map(p => game.totals[p.id]));
  for (const player of game.players) {
    const td = cell(leaders, 'td');
    if (game.rounds.length && game.totals[player.id] === highest) {
      const crown = icon('crown');
      crown.classList.add('crown');
      crown.removeAttribute('aria-hidden');
      crown.setAttribute('role', 'img');
      crown.setAttribute('aria-label', `${player.name}: leader`);
      td.append(crown);
    }
  }
  cell(leaders, 'td');
  const names = element('tr');
  cell(names, 'th', 'Round').scope = 'col';
  for (const player of game.players) {
    const th = cell(names, 'th');
    th.scope = 'col';
    const content = element('span', 'player');
    const name = element('span', 'player-name', player.name);
    name.title = player.name;
    content.append(cardImage(player.card), name);
    th.append(content);
  }
  const actions = cell(names, 'th');
  actions.scope = 'col';
  actions.append(element('span', 'sr-only', 'Actions'));
  thead.append(leaders, names);
  table.append(thead);
  const tbody = element('tbody');
  for (const round of game.rounds) appendRound(tbody, round.number, round.scores, editing === round.number);
  if (editing === 'new') appendRound(tbody, game.rounds.length + 1, null, true);
  if (!game.rounds.length && editing === null) {
    const row = element('tr');
    const td = cell(row, 'td', 'No rounds recorded yet.');
    td.className = 'empty';
    td.colSpan = game.players.length + 2;
    tbody.append(row);
  }
  table.append(tbody);
  const foot = element('tfoot');
  const totals = element('tr');
  cell(totals, 'th', 'Total').scope = 'row';
  game.players.forEach(p => cell(totals, 'td', String(game.totals[p.id])));
  cell(totals, 'td');
  foot.append(totals);
  table.append(foot);
  sizeScoreTable(table);
  updateRoundButtons();
}

// Derive sizing from the snapshot, not rendered cells: editing a round must not
// shrink the table merely because its scores are now represented by input elements.
function sizeScoreTable(table) {
  let widest = 0;
  for (const player of game.players) {
    widest = Math.max(widest, String(game.totals[player.id]).length);
    for (const round of game.rounds) {
      widest = Math.max(widest, String(round.scores[player.id]).length);
    }
  }
  table.style.minWidth = widest > 6 ? `${134 + game.players.length * (widest * 9 + 12)}px` : '';
}

function beginEdit(number) {
  if (busy || editing !== null) return;
  error();
  editing = number;
  showScoreboard();
  $('scores').querySelector('.score-input')?.focus();
}

$('player-count').addEventListener('change', renderSetupPlayers);
$('players').addEventListener('change', updateCardChoices);
$('setup-form').addEventListener('submit', event => {
  event.preventDefault();
  const fields = [...$('players').querySelectorAll('fieldset')];
  const names = fields.map(field => field.querySelector('.name-input').value.trim());
  const selected = fields.map(field => field.querySelector('input:checked')?.value);
  if (names.some(name => !name) || selected.some(card => !card)) {
    error('Enter a name and select a card for every player.');
    return;
  }
  mutate('POST', '', { names, cards: selected });
});
$('new-game').addEventListener('click', showSetup);
$('cancel-setup').addEventListener('click', () => { error(); showScoreboard(); });
$('add-round').addEventListener('click', () => beginEdit('new'));
$('cancel-round').addEventListener('click', () => { editing = null; error(); showScoreboard(); });
$('round-form').addEventListener('submit', event => {
  event.preventDefault();
  if (editing === null || busy) return;
  const scores = [];
  for (const input of $('scores').querySelectorAll('.score-input')) {
    const value = input.value.trim();
    const score = Number(value);
    if (!/^[+-]?\d+$/.test(value) || !Number.isInteger(score) || score < -2147483648 || score > 2147483647) {
      error('Enter a whole-number score for every player (negative scores are allowed).');
      input.focus();
      return;
    }
    scores.push({ playerId: Number(input.dataset.playerId), score });
  }
  mutate(editing === 'new' ? 'POST' : 'PUT', editing === 'new' ? '/rounds' : `/rounds/${editing}`, { scores });
});

(async function initialize() {
  try {
    game = await request('GET');
    showScoreboard();
  } catch (problem) {
    if (problem.status === 404) showSetup();
    else error('Unable to load game. Refresh the page to try again.');
  } finally { $('loading').hidden = true; }
})();
