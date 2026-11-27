// ============================================================================
// cube-move-tables.js
// 由几何内核推导 6 个面的置换表，做数学自检，并生成 Java 源文件 CubeMoves.java。
//
// 运行: node tools/cube-move-tables.js [输出Java文件路径]
// ============================================================================
'use strict';
const fs = require('fs');
const path = require('path');
const G = require('./cube-geometry');

const { FACES, PERMS, solvedState, applySequence, facelets } = G;

let checks = 0;
const eq = (label, cond) => {
  checks++;
  if (!cond) throw new Error('自检失败: ' + label);
  console.log('  ok  ' + label);
};

const SOLVED = solvedState();
const SOLVED_KEY = SOLVED.join('');
const same = (a, b) => a.length === b.length && a.every((v, i) => v === b[i]);
const applyFace = (state, face) => applySequence(state, [face]);

// ------------------------------------------------------------------ 自检
console.log('几何与群论自检:');

for (const face of FACES) {
  let s = SOLVED.slice();
  for (let k = 1; k <= 4; k++) {
    s = applyFace(s, face);
    if (k < 4 && s.join('') === SOLVED_KEY) throw new Error(`${face} 的周期不是 4`);
  }
  eq(`${face} 转 4 次回到原状`, same(s, SOLVED));
}

for (const face of FACES) {
  const p = PERMS[face].dest;
  const seen = new Set();
  const cycles = [];
  for (let i = 0; i < 54; i++) {
    if (seen.has(i)) continue;
    const cyc = [];
    let j = i;
    while (!seen.has(j)) { seen.add(j); cyc.push(j); j = p[j]; }
    if (cyc.length > 1) cycles.push(cyc);
  }
  eq(`${face}: 5 个 4-循环（共 20 个贴纸）`,
      cycles.length === 5 && cycles.every((c) => c.length === 4));
}

{
  const sexy = ['R', 'U', "R'", "U'"];
  let s = SOLVED.slice();
  let order = -1;
  for (let k = 1; k <= 12; k++) {
    s = applySequence(s, sexy);
    if (same(s, SOLVED)) { order = k; break; }
  }
  eq(`(R U R' U') 的阶为 6（实测 ${order}）`, order === 6);
}

{
  // 状态里存的是颜色：U=W(白) R=R(红) F=G(绿) D=Y(黄) L=O(橙) B=B(蓝)
  const s2 = applyFace(SOLVED, 'U');
  eq('U 顺时针: F 顶行 -> L 顶行', s2[36] === 'G' && s2[37] === 'G' && s2[38] === 'G');
  const s3 = applyFace(SOLVED, 'R');
  eq('R 顺时针: F 右列 -> U 右列', s3[2] === 'G' && s3[5] === 'G' && s3[8] === 'G');
  const s4 = applyFace(SOLVED, 'F');
  eq('F 顺时针: U 底行 -> R 左列', s4[9] === 'W' && s4[12] === 'W' && s4[15] === 'W');
  const s5 = applyFace(SOLVED, 'D');
  eq('D 顺时针: F 底行 -> R 底行', s5[15] === 'G' && s5[16] === 'G' && s5[17] === 'G');
  const s6 = applyFace(SOLVED, 'L');
  eq('L 顺时针: F 左列 -> D 左列', s6[27] === 'G' && s6[30] === 'G' && s6[33] === 'G');
  const s7 = applyFace(SOLVED, 'B');
  eq('B 顺时针: U 顶行 -> L 左列', s7[36] === 'W' && s7[39] === 'W' && s7[42] === 'W');
}

{
  // 每个贴纸的格点必须落在"它自己那个面"的平面上：法线与该点同向、且该轴坐标=±1
  // （注意：不同面的贴纸可以共用同一个角/棱上的格点，所以只检查"位置+法线"的唯一性）
  let bad = 0;
  for (const f of facelets) {
    const n = G.NORMAL[f.face];
    const proj = f.p[0] * n[0] + f.p[1] * n[1] + f.p[2] * n[2];
    if (proj !== 1) bad++;
  }
  eq('54 个贴纸都落在自己那个面上', bad === 0);
  eq('"位置 + 法线"组合互不重复', G.byKey.size === 54);
  for (const face of FACES) {
    const pts = new Set(facelets.filter((f) => f.face === face).map((f) => f.p.join(',')));
    if (pts.size !== 9) throw new Error(`${face} 面的格点有重复`);
  }
  eq('每个面的 9 个格点互不重复', true);
}

// ------------------------------------------------------------------ 输出 Java
function javaArray(name, arr) {
  const lines = [];
  for (let i = 0; i < 54; i += 9) {
    lines.push('            ' + arr.slice(i, i + 9).map((v) => String(v).padStart(2, ' ')).join(', ') + ',');
  }
  return `    // ${name}\n    private static final int[] ${name} = {\n${lines.join('\n')}\n    };\n`;
}

let java = '';
java += '// ============================================================================\n';
java += '// CubeMoves.java —— 本文件由 tools/cube-move-tables.js 机械生成，请勿手改。\n';
java += '// 由 3D 旋转几何推导出 6 个面（顺时针 90°）的贴纸置换表。\n';
java += '// 应用规则: next[i] = cur[PERM[face][i]]\n';
java += '//   face 顺序: 0=U 1=R 2=F 3=D 4=L 5=B\n';
java += '//   facelet 顺序: U(0..8) R(9..17) F(18..26) D(27..35) L(36..44) B(45..53)\n';
java += '// ============================================================================\n';
java += 'package com.cubeassist.core;\n\n';
java += 'public final class CubeMoves {\n\n';
java += '    public static final int U = 0, R = 1, F = 2, D = 3, L = 4, B = 5;\n\n';
for (const face of FACES) java += javaArray(face + '_PERM', PERMS[face].src) + '\n';
java += '    public static final int[][] PERM = { U_PERM, R_PERM, F_PERM, D_PERM, L_PERM, B_PERM };\n\n';
java += '    private CubeMoves() {\n    }\n}\n';

const outPath = process.argv[2] || path.join(__dirname, '..', 'cubeassist', 'app', 'src', 'main',
  'java', 'com', 'cubeassist', 'core', 'CubeMoves.java');
fs.mkdirSync(path.dirname(outPath), { recursive: true });
fs.writeFileSync(outPath, java, 'utf8');
console.log('\n已生成: ' + outPath);

const jsonPath = path.join(__dirname, 'move-tables.json');
const dump = { faces: FACES, perm: {} };
for (const face of FACES) dump.perm[face] = PERMS[face].src;
fs.writeFileSync(jsonPath, JSON.stringify(dump, null, 2), 'utf8');
console.log('已导出: ' + jsonPath);
console.log(`\n共 ${checks} 项自检通过。`);