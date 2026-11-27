// ============================================================================
// verify-model.js —— 在没有 JDK / Android SDK 的机器上，尽量多验证"纯逻辑"部分
//
// 覆盖：
//   A. 生成的 CubeMoves.java 里的数组字面量 == 几何推导结果（防止生成/写盘出错）
//   B. 展开图布局与 3D 几何是否自洽（U 在 F 上方、L/R/B 在 F 左右、D 在 F 下方）
//   C. Move 记号解析的各种写法
//   D. CubeModel 的 颜色→面字母 映射（含"非标准配色"的情况）
//   E. CubeModel.check() 的各种非法输入
//   F. CubeNetView 的点击命中 → facelet 下标映射
//
// 运行: node tools/verify-model.js
// ============================================================================
'use strict';
const fs = require('fs');
const path = require('path');
const G = require('./cube-geometry');

let pass = 0;
let fail = 0;
const check = (label, cond, extra) => {
  if (cond) { pass++; console.log('  ✓ ' + label); }
  else { fail++; console.log('  ✗ ' + label + (extra ? ' → ' + extra : '')); }
};

const FACELETS = 54;
const COLORS = 'WRGYOB';
const SOLVED_COLORS = 'WRGYOB'; // U=W R=R F=G D=Y L=O B=B
const FACE_ORDER = 'URFDLB';

// ---------------------------------------------------------------- A. 数组一致性
console.log('A. CubeMoves.java 与几何推导一致');
const javaPath = path.join(__dirname, '..', 'cubeassist', 'app', 'src', 'main', 'java',
  'com', 'cubeassist', 'core', 'CubeMoves.java');
const javaSrc = fs.readFileSync(javaPath, 'utf8');
for (const face of G.FACES) {
  const m = javaSrc.match(new RegExp(`${face}_PERM\\s*=\\s*\\{([\\s\\S]*?)\\};`));
  if (!m) { check(`${face}_PERM 存在`, false); continue; }
  const nums = m[1].split(',').map((s) => s.trim()).filter((s) => s.length > 0).map(Number);
  const expected = G.PERMS[face].src;
  check(`${face}_PERM（${nums.length} 个值）与推导结果相同`,
      nums.length === 54 && nums.every((v, i) => v === expected[i]));
}

// ---------------------------------------------------------------- B. 展开图自洽
console.log('\nB. 展开图布局与 3D 几何自洽');
const posKey = (face, r, c) => G.position(face, r, c).join(',');
{
  let okU = true;
  let okD = true;
  let okL = true;
  let okR = true;
  let okB = true;
  for (let i = 0; i < 3; i++) {
    // U 的底行(r=2) 与 F 的顶行(r=0) 应该落在同一批点上（共用一条棱）
    if (posKey('U', 2, i) !== posKey('F', 0, i)) okU = false;
    // D 的顶行(r=0) 与 F 的底行(r=2) 共用一条棱
    if (posKey('D', 0, i) !== posKey('F', 2, i)) okD = false;
    // L 的右列(c=2) 与 F 的左列(c=0) 共用一条棱
    if (posKey('L', i, 2) !== posKey('F', i, 0)) okL = false;
    // R 的左列(c=0) 与 F 的右列(c=2) 共用一条棱
    if (posKey('R', i, 0) !== posKey('F', i, 2)) okR = false;
    // B 的左列(c=0) 与 R 的右列(c=2) 共用一条棱（展开图里 B 紧挨 R 的右边）
    if (posKey('B', i, 0) !== posKey('R', i, 2)) okB = false;
  }
  check('U 面板下边缘贴着 F 上边缘（U 行 2 ↔ F 行 0）', okU);
  check('D 面板上边缘贴着 F 下边缘（D 行 0 ↔ F 行 2）', okD);
  check('L 面板右边缘贴着 F 左边缘（L 列 2 ↔ F 列 0）', okL);
  check('R 面板左边缘贴着 F 右边缘（R 列 0 ↔ F 列 2）', okR);
  check('B 面板左边缘贴着 R 右边缘（B 列 0 ↔ R 列 2）', okB);
}

// ---------------------------------------------------------------- C. Move 解析
console.log('\nC. Move 记号解析');
// 与 core/Move.java 的 parseSequence 逻辑保持一致
function parseSequence(text) {
  const out = [];
  if (!text) return out;
  let i = 0;
  while (i < text.length) {
    const ch = text[i];
    const f = FACE_ORDER.indexOf(ch.toUpperCase());
    if (f < 0) { i++; continue; }
    i++;
    let prime = false;
    let half = false;
    while (i < text.length) {
      const d = text[i];
      if (d === "'" || d === '\u2019' || d === '\u2032') { prime = true; i++; }
      else if (d === '2') { half = true; i++; }
      else break;
    }
    out.push({ face: ch.toUpperCase(), turns: half ? 2 : (prime ? 3 : 1) });
  }
  return out;
}
const tokenOf = (m) => (m.turns === 2 ? m.face + '2' : (m.turns === 3 ? m.face + "'" : m.face));

{
  const cases = [
    ["R", ["R"]],
    ["R'", ["R'"]],
    ["R2", ["R2"]],
    ["R2'", ["R2"]],
    ["R'2", ["R2"]],
    ["R U R' U'", ['R', 'U', "R'", "U'"]],
    ["UR2F'BL", ['U', 'R2', "F'", 'B', 'L']],
    ["u r' f2", ['U', "R'", 'F2']],
    ["x y z R", ['R']],
    ["R, U;  F2", ['R', 'U', 'F2']],
    ["", []],
  ];
  for (const [input, expected] of cases) {
    const got = parseSequence(input).map(tokenOf);
    check(`"${input}" → [${got.join(' ')}]`, JSON.stringify(got) === JSON.stringify(expected),
        '期望 ' + JSON.stringify(expected));
  }
}

// ---------------------------------------------------------------- D. 状态映射
console.log('\nD. 颜色 → 面字母 映射');
// 与 core/CubeModel.toFaceletString() 一致的实现
function toFaceletString(state) {
  const colorToFace = {};
  for (let f = 0; f < 6; f++) {
    const color = state[f * 9 + 4];
    if (colorToFace[color]) throw new Error('两个面的中心块颜色相同: ' + color);
    colorToFace[color] = FACE_ORDER[f];
  }
  return state.map((c) => {
    if (!colorToFace[c]) throw new Error('颜色没有对应的面: ' + c);
    return colorToFace[c];
  }).join('');
}

{
  const solved = G.solvedState();
  const facelets = toFaceletString(solved);
  const expected = 'U'.repeat(9) + 'R'.repeat(9) + 'F'.repeat(9) + 'D'.repeat(9) + 'L'.repeat(9) + 'B'.repeat(9);
  check('已复原状态 → 标准 facelet 串', facelets === expected, facelets);

  // 非标准配色（例如把整颗魔方换了一套配色）：中心块决定面名，结果仍应是标准串
  const remap = { W: 'O', R: 'G', G: 'R', Y: 'B', O: 'Y', B: 'W' };
  const recolored = solved.map((c) => remap[c]);
  check('换一套配色后仍得到标准 facelet 串', toFaceletString(recolored) === expected,
      toFaceletString(recolored));

  // 打乱后：必须是合法的 6 色各 9 个，且与原状态不同
  const scrambled = G.applySequence(solved, ['R', 'U', "R'", "U'", 'F2', 'D', 'L2', "B'", 'R2', 'U2', "F'"]);
  const counts = {};
  for (const c of scrambled) counts[c] = (counts[c] || 0) + 1;
  check('打乱后 6 种颜色各 9 个', COLORS.split('').every((c) => counts[c] === 9));
  check('打乱后状态确实变了', scrambled.join('') !== solved.join(''));

  // 打乱 + 逆序取反 = 复原
  const seq = ['R', 'U', "R'", 'U2', "F'"];
  const inverse = seq.slice().reverse().map((t) => {
    if (t.includes('2')) return t;
    return t.includes("'") ? t[0] : t[0] + "'";
  });
  const back = G.applySequence(G.applySequence(solved, seq), inverse);
  check('打乱 + 逆序取反 = 复原', back.join('') === solved.join(''));
  check('Kociemba 串长度为 54', toFaceletString(scrambled).length === 54);
}

// ---------------------------------------------------------------- E. check()
console.log('\nE. 合法性检查');
function checkState(state) {
  const counts = {};
  for (const c of state) {
    if (COLORS.indexOf(c) < 0) return '未填色';
    counts[c] = (counts[c] || 0) + 1;
  }
  for (const c of COLORS) if ((counts[c] || 0) !== 9) return '数量不对';
  const seen = new Set();
  for (let f = 0; f < 6; f++) {
    const c = state[f * 9 + 4];
    if (seen.has(c)) return '中心块重复';
    seen.add(c);
  }
  return null;
}
{
  const solved = G.solvedState();
  check('已复原状态通过检查', checkState(solved) === null);
  const withUnknown = solved.slice(); withUnknown[7] = '?';
  check('有未填色格子会被拒绝', checkState(withUnknown) === '未填色');
  const badCount = solved.slice(); badCount[9] = 'W';
  check('颜色数量不对会被拒绝', checkState(badCount) === '数量不对');
  // 让两个面的中心块同色，同时保持 6 种颜色各 9 个（换掉 U 中心，并把 R 面一格改成白）
  const badCenter = solved.slice();
  badCenter[4] = 'R';
  badCenter[9] = 'W';
  check('两个中心块同色会被拒绝', checkState(badCenter) === '中心块重复', String(checkState(badCenter)));
}

// ---------------------------------------------------------------- F. 点击命中映射
console.log('\nF. 展开图点击 → facelet 下标');
const PANEL_COL = { U: 1, R: 2, F: 1, D: 1, L: 0, B: 3 };
const PANEL_ROW = { U: 0, R: 1, F: 1, D: 2, L: 1, B: 1 };
function faceAt(pc, pr) {
  for (const f of G.FACES) if (PANEL_COL[f] === pc && PANEL_ROW[f] === pr) return f;
  return -1;
}
function hitTest(col, row) {
  const face = faceAt(Math.floor(col / 3), Math.floor(row / 3));
  if (face === -1) return -1;
  const fi = FACE_ORDER.indexOf(face);
  return fi * 9 + (row % 3) * 3 + (col % 3);
}
{
  let ok = true;
  let details = '';
  for (let fi = 0; fi < 6; fi++) {
    const face = FACE_ORDER[fi];
    for (let r = 0; r < 3; r++) {
      for (let c = 0; c < 3; c++) {
        const col = PANEL_COL[face] * 3 + c;
        const row = PANEL_ROW[face] * 3 + r;
        const idx = hitTest(col, row);
        if (idx !== fi * 9 + r * 3 + c) {
          ok = false;
          details += `${face}[${r}][${c}]→${idx} `;
        }
      }
    }
  }
  check('54 个格子的点击都映射到正确的 facelet 下标', ok, details);
  check('空白区域的点击返回 -1', hitTest(0, 0) === -1 && hitTest(9, 6) === -1);
}

// ---------------------------------------------------------------- 汇总
console.log('');
console.log(`通过 ${pass} 项，失败 ${fail} 项。`);
process.exit(fail === 0 ? 0 : 1);