'use strict';
// Scripted design fixtures only. No solver, answer checking, saves or real unlocks.
const artRoot = '../../app/src/main/assets/art/';
const examples = {
  restoration: {
    type: 'Restoration Day', title: 'An Uncertain Sketch',
    story: 'The first survey misplaced part of the pattern. The surviving tablet can set it right.',
    art: 'amphora_olive', crop: { side: .78, x: .5, y: .48 },
    discovery: 'A vessel, in colour', note: 'A painted detail from the olive amphora, brought back into focus.',
    question: 'What can you trust?',
    thinking: 'Some pencilled marks are right. Some are not. Compare the sketch against reliable clues, rather than simply erasing everything.',
    material: 'Provisional pencil marks', materialCopy: 'Dashed outlines and hatching distinguish sketch claims from player marks.',
    help: 'Trust the clues, not every pencil mark. All sketch cells can be edited. In the planned game, undo will restore a previous stroke without a penalty.',
    stages: [
      ['Evidence, not instructions.', 'The excavation opens with a mixed provisional sketch. Its marks are visibly different, but incorrect positions are not disclosed.', 'Some pencilled marks may be misplaced. Trust the clues.'],
      ['A clearer interpretation.', 'As the player edits the tracing, their marks replace the pencil treatment. Colour follows every filled mark, not just correct ones.', 'Illustrative progress: the tracing is taking shape.'],
      ['Let the painting breathe.', 'Grid, crosses and annotations disappear. The full colour detail is shown and the discovery is recorded.', 'Restored detail · completion preview']
    ]
  },
  sealed: {
    type: 'Sealed Discovery', title: 'Beneath the Harbour Floor',
    story: 'Hardened sediment covers the lower chamber. Record the exposed edge to loosen it.',
    art: 'galley_harbor', crop: { side: .82, x: .47, y: .45 },
    discovery: 'The harbour, revealed', note: 'Sail and stone emerge from beneath the last covering.',
    question: 'How do you open the way?',
    thinking: 'Solve an exposed, marked line to release the next region. A carefully authored sequence creates progress within one excavation.',
    material: 'Layered sediment covers', materialCopy: 'Hatched stone denotes inaccessible cells. A marked clue identifies the next release line.',
    help: 'In the planned game, resolve every cell in the marked exposed line using fills and crosses. Matching its visible clue opens the next region. Opened regions stay open.',
    stages: [
      ['A visible next step.', 'The marked first row is accessible. Below it, two coherent coverings promise a larger composition. These are not random locked cells.', 'Resolve the marked top row to lift the next covering.'],
      ['The board opens up.', 'A released middle band exposes new working space. The next marked accessible row leads to the final section.', 'First covering lifted · resolve the next marked row.'],
      ['One connected discovery.', 'The last layer and solving marks leave the composition. Unlocks and completion are persisted before the final presentation.', 'Every region opened · completion preview']
    ]
  },
  lost: {
    type: 'Lost Records', title: 'The Salt-Worn Tablet',
    story: 'Salt erased part of the inscription. The surviving records still tell the whole story.',
    art: 'dolphins_courtyard', crop: { side: .76, x: .5, y: .5 },
    discovery: 'An azure courtyard', note: 'A colour detail from the courtyard, its damaged record made whole.',
    question: 'What can the crossings tell you?',
    thinking: 'Whole clues are missing. Intersections and surviving inscriptions must be enough to find the unique solution without guessing.',
    material: 'Weathered clue surfaces', materialCopy: 'A broken inscription symbol means missing information, never a zero clue.',
    help: 'Some entire clues are missing. Use surviving rows and columns to deduce the cells. There is no number-entry tool. Missing inscriptions return at completion, not when a guessed line happens to be correct.',
    stages: [
      ['Missing, not empty.', 'Damaged clue slots are clearly distinct from zero clues. No ordinary hint may secretly use their original numbers.', 'Some inscriptions are missing. Follow the surviving crossings.'],
      ['Recover the pattern through logic.', 'The missing inscriptions stay missing during play. They do not turn into a hidden answer-checking mechanism.', 'Illustrative progress: the missing clues remain concealed.'],
      ['The record is whole again.', 'Completion restores the inscriptions before the board furniture gives way to the painting. Here the final frame illustrates that destination.', 'Pattern recovered · completion preview']
    ]
  }
};
const state = { kind: 'restoration', stage: 0, view: 'board', image: null };
const byId = id => document.getElementById(id);
const setText = (id, value) => { byId(id).textContent = value; };
const fixtureRows = ['0011110000','0110011000','1100001100','1001100100','1011110100','1011110100','1001100100','1100001100','0110011000','0011110000'];
const rowClues = ['4','2 2','2 2','1 2 1','1 4 1','1 4 1','1 2 1','2 2','2 2','4'];
const colClues = ['6','2 2','2 2','1 4 1','1 2 1','1 2 1','2 2','6','0','0'];
function composition(image, config) {
  const side = Math.min(image.naturalWidth, image.naturalHeight) * config.side;
  return { side, x: (image.naturalWidth - side) * config.x, y: (image.naturalHeight - side) * config.y, width: image.naturalWidth, height: image.naturalHeight };
}
function paintArt() {
  const example = examples[state.kind];
  const image = state.image;
  if (!image || !image.complete || !image.naturalWidth) return;
  const c = composition(image, example.crop);
  const root = document.documentElement.style;
  root.setProperty('--art', `url('${artRoot}${example.art}.webp')`);
  root.setProperty('--art-size', `${c.width / c.side * 100}% ${c.height / c.side * 100}%`);
  root.setProperty('--art-position', `${c.width === c.side ? 0 : c.x / (c.width - c.side) * 100}% ${c.height === c.side ? 0 : c.y / (c.height - c.side) * 100}%`);
  const outline = byId('crop-outline').style;
  outline.left = `${c.x / c.width * 100}%`;
  outline.top = `${c.y / c.height * 100}%`;
  outline.width = `${c.side / c.width * 100}%`;
  outline.height = `${c.side / c.height * 100}%`;
  document.querySelectorAll('.grid-cell.filled').forEach(cell => {
    const unit = c.side / 10;
    cell.style.setProperty('--cell-bg-size', `${c.width / unit * 100}% ${c.height / unit * 100}%`);
    cell.style.setProperty('--cell-bg-position', `${(c.x + Number(cell.dataset.x) * unit) / (c.width - unit) * 100}% ${(c.y + Number(cell.dataset.y) * unit) / (c.height - unit) * 100}%`);
  });
}
function buildBoard() {
  const board = byId('board');
  board.replaceChildren();
  board.setAttribute('aria-label', `${examples[state.kind].type}: scripted ${state.stage === 0 ? 'opening' : 'progress'} board with illustrative clues and marks, not a playable or validated puzzle`);
  const corner = document.createElement('div');
  corner.className = 'clue';
  corner.textContent = '10×10';
  board.append(corner);
  for (let x = 0; x < 10; x++) {
    const clue = document.createElement('div');
    const missing = state.kind === 'lost' && [2, 6].includes(x);
    clue.className = `clue column${missing ? ' missing' : ''}`;
    clue.textContent = missing ? '⋯' : colClues[x].split(' ').join('\n');
    board.append(clue);
  }
  for (let y = 0; y < 10; y++) {
    const clue = document.createElement('div');
    const missing = state.kind === 'lost' && y === 4;
    const trigger = state.kind === 'sealed' && y === (state.stage === 0 ? 0 : 4);
    clue.className = `clue row${missing ? ' missing' : ''}${trigger ? ' trigger' : ''}`;
    clue.textContent = missing ? '⋯' : rowClues[y];
    board.append(clue);
    for (let x = 0; x < 10; x++) {
      const cell = document.createElement('div');
      cell.dataset.x = x;
      cell.dataset.y = y;
      cell.className = 'grid-cell';
      if (x === 4) cell.classList.add('major-right');
      if (y === 4) cell.classList.add('major-bottom');
      const covered = state.kind === 'sealed' && y >= (state.stage === 0 ? 3 : 7);
      if (covered) cell.classList.add('covered');
      else {
        const drawn = state.stage === 1 ? (x + y * 3) % 5 !== 0 : (x * 3 + y * 7) % 9 < 3;
        if (drawn) {
          // Deliberate visual marks, including unreliable claims. Never answer filtering.
          const fill = state.kind === 'restoration' && state.stage === 0 ? (x + y) % 3 !== 0 : fixtureRows[y][x] === '1';
          if (fill) cell.classList.add('filled');
          else cell.textContent = '×';
          if (state.kind === 'restoration' && (state.stage === 0 || (x + y) % 7 === 0)) cell.classList.add('sketch');
        }
      }
      board.append(cell);
    }
  }
  paintArt();
}
function render() {
  const e = examples[state.kind];
  const [title, copy, caption] = e.stages[state.stage];
  for (const prefix of ['home', 'board']) {
    setText(`${prefix}-kind`, e.type);
    setText(`${prefix}-title`, e.title);
    setText(`${prefix}-story`, e.story);
  }
  setText('thinking-title', e.question);
  setText('thinking-copy', e.thinking);
  setText('stage-title', title);
  setText('stage-copy', copy);
  setText('board-caption', caption);
  setText('material-name', e.material);
  setText('material-copy', e.materialCopy);
  byId('material-icon').className = `material-icon ${state.kind}`;
  setText('discovery-name', e.discovery);
  setText('discovery-note', e.note);
  setText('record-title', e.discovery);
  setText('record-note', e.note);
  setText('record-kind', e.type);
  setText('record-type', e.type);
  setText('crop-title', e.discovery);
  setText('help-title', e.type);
  setText('help-copy', e.help);
  for (const view of ['home', 'board', 'record']) byId(`${view}-view`).hidden = state.view !== view;
  const complete = state.stage === 2;
  byId('board').hidden = complete;
  byId('finished-art').hidden = !complete;
  byId('solving-controls').hidden = complete;
  byId('completion-panel').hidden = !complete;
  document.querySelectorAll('[data-kind]').forEach(button => markSelected(button, button.dataset.kind === state.kind));
  document.querySelectorAll('[data-stage]').forEach(button => markSelected(button, Number(button.dataset.stage) === state.stage));
  document.querySelectorAll('[data-view]').forEach(button => markSelected(button, button.dataset.view === state.view));
  buildBoard();
}
function markSelected(button, selected) {
  button.classList.toggle('active', selected);
  button.setAttribute('aria-pressed', String(selected));
}
function loadExample() {
  const e = examples[state.kind];
  const image = new Image();
  state.image = image;
  image.onload = () => { if (state.image === image) paintArt(); };
  image.src = `${artRoot}${e.art}.webp`;
  byId('source-image').src = image.src;
  byId('source-image').alt = `Full ${e.art.replaceAll('_', ' ')} painting; outlined area shows the provisional daily crop`;
  render();
}
document.querySelectorAll('[data-kind]').forEach(button => button.addEventListener('click', () => {
  state.kind = button.dataset.kind;
  state.stage = 0;
  state.view = 'board';
  loadExample();
}));
document.querySelectorAll('[data-stage]').forEach(button => button.addEventListener('click', () => {
  state.stage = Number(button.dataset.stage);
  state.view = 'board';
  render();
}));
document.querySelectorAll('[data-view]').forEach(button => button.addEventListener('click', () => {
  state.view = button.dataset.view;
  render();
}));
byId('begin').addEventListener('click', () => { state.view = 'board'; render(); });
byId('back').addEventListener('click', () => { state.view = 'home'; render(); });
byId('see-record').addEventListener('click', () => { state.view = 'record'; render(); });
byId('return-entry').addEventListener('click', () => { state.view = 'home'; render(); });
byId('help').addEventListener('click', () => byId('help-dialog').showModal());
byId('close-help').addEventListener('click', () => byId('help-dialog').close());
loadExample();
