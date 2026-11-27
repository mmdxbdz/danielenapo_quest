// ============================================================================
// cube-geometry.js —— 3x3 魔方的几何内核（纯数学，无第三方依赖）
//
// 约定（与 Kociemba 官方 facelet 编号一致）：
//   U: 0..8, R: 9..17, F: 18..26, D: 27..35, L: 36..44, B: 45..53
//   每个面 9 格行优先，方向 = 从该面外侧看过去的正视图。
//   展开图：
//              U
//          L   F   R   B
//              D
// 坐标系：F 面向 +z，R 面向 +x，U 面向 +y（右手系）。
// ============================================================================
'use strict';

const FACES = ['U', 'R', 'F', 'D', 'L', 'B'];

const NORMAL = {
  U: [0, 1, 0],
  R: [1, 0, 0],
  F: [0, 0, 1],
  D: [0, -1, 0],
  L: [-1, 0, 0],
  B: [0, 0, -1],
};

/** (面, 行, 列) → 立方体表面的格点坐标 */
function position(face, r, c) {
  switch (face) {
    case 'U': return [c - 1, 1, r - 1];   // 行 0 = 后方(-z)
    case 'D': return [c - 1, -1, 1 - r];  // 行 0 = 前方(+z)
    case 'F': return [c - 1, 1 - r, 1];
    case 'B': return [1 - c, 1 - r, -1];
    case 'R': return [1, 1 - r, 1 - c];   // 列 0 = 前方(+z)，与 F 相邻
    case 'L': return [-1, 1 - r, c - 1];  // 列 2 = 前方(+z)，与 F 相邻
    default: throw new Error('未知的面: ' + face);
  }
}

const key = (p, n) => `${p[0]},${p[1]},${p[2]}|${n[0]},${n[1]},${n[2]}`;

/** 54 个 facelet 的元信息 */
const facelets = [];
const byKey = new Map();
FACES.forEach((face, fi) => {
  for (let r = 0; r < 3; r++) {
    for (let c = 0; c < 3; c++) {
      const p = position(face, r, c);
      const n = NORMAL[face];
      const idx = fi * 9 + r * 3 + c;
      const f = { idx, face, r, c, p, n };
      facelets.push(f);
      const k = key(p, n);
      if (byKey.has(k)) throw new Error('facelet 重复: ' + k);
      byKey.set(k, f);
    }
  }
});
if (facelets.length !== 54) throw new Error('facelet 数量必须是 54');

/** Rodrigues 旋转：绕单位轴 axis 转 sign*90°，sign ∈ {+1,-1}（整数运算） */
function rotate(v, axis, sign) {
  const dot = v[0] * axis[0] + v[1] * axis[1] + v[2] * axis[2];
  const cross = [
    axis[1] * v[2] - axis[2] * v[1],
    axis[2] * v[0] - axis[0] * v[2],
    axis[0] * v[1] - axis[1] * v[0],
  ];
  return [
    cross[0] * sign + axis[0] * dot,
    cross[1] * sign + axis[1] * dot,
    cross[2] * sign + axis[2] * dot,
  ];
}

/**
 * 某个面顺时针 90°（从该面外侧看 = 绕外法线转 -90°）的置换表
 * @returns {{dest:number[], src:number[]}} dest[i]=贴纸 i 移动到的位置；src[j]=位置 j 的来源
 */
function buildPerm(face) {
  const n = NORMAL[face];
  const dest = new Array(54);
  let moved = 0;
  for (const f of facelets) {
    const inLayer = f.p[0] * n[0] + f.p[1] * n[1] + f.p[2] * n[2] === 1;
    if (!inLayer) { dest[f.idx] = f.idx; continue; }
    const p2 = rotate(f.p, n, -1);
    const n2 = rotate(f.n, n, -1);
    const target = byKey.get(key(p2, n2));
    if (!target) throw new Error(`${face} 移动 ${f.face}[${f.r}][${f.c}] 找不到目标`);
    dest[f.idx] = target.idx;
    if (target.idx !== f.idx) moved++;  // 中心格是本层固定点
  }
  if (moved !== 20) throw new Error(`${face} 应移动 20 个贴纸，实际 ${moved}`);
  const src = new Array(54);
  for (let i = 0; i < 54; i++) src[dest[i]] = i;
  return { dest, src };
}

/** 6 个面（顺时针 90°）的置换表 */
function buildAllPerms() {
  const out = {};
  for (const face of FACES) out[face] = buildPerm(face);
  return out;
}

const PERMS = buildAllPerms();

/** 已复原状态（颜色字母 W R G Y O B，按 U R F D L B 顺序） */
function solvedState() {
  const s = [];
  for (let f = 0; f < 6; f++) for (let i = 0; i < 9; i++) s.push('WRGYOB'[f]);
  return s;
}

/** 对状态数组施加 "R"/"R2"/"R'" 序列 */
function applySequence(state, tokens) {
  let cur = state.slice();
  for (const t of tokens) {
    const face = t[0].toUpperCase();
    const perm = PERMS[face].src;
    let times = 1;
    if (t.includes('2')) times = 2;
    else if (t.includes("'")) times = 3;
    for (let k = 0; k < times; k++) {
      const next = new Array(54);
      for (let i = 0; i < 54; i++) next[i] = cur[perm[i]];
      cur = next;
    }
  }
  return cur;
}

module.exports = {
  FACES,
  NORMAL,
  position,
  key,
  facelets,
  byKey,
  rotate,
  buildPerm,
  PERMS,
  solvedState,
  applySequence,
};