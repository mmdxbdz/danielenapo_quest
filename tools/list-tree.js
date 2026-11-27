// 从 web_fetch 保存的 GitHub tree JSON 转储里，列出所有文件路径（便于确认上游工程结构）
const fs = require('fs');

const file = process.argv[2];
const raw = fs.readFileSync(file, 'utf8');
const start = raw.indexOf('{"sha"');
if (start < 0) {
  console.error('找不到 JSON 起点');
  process.exit(1);
}
let depth = 0;
let end = -1;
let inStr = false;
let esc = false;
for (let i = start; i < raw.length; i++) {
  const ch = raw[i];
  if (inStr) {
    if (esc) esc = false;
    else if (ch === '\\') esc = true;
    else if (ch === '"') inStr = false;
    continue;
  }
  if (ch === '"') inStr = true;
  else if (ch === '{') depth++;
  else if (ch === '}') {
    depth--;
    if (depth === 0) { end = i + 1; break; }
  }
}
const json = JSON.parse(raw.slice(start, end));
const files = json.tree.filter((n) => n.type === 'blob');
const skip = /^(java\/src\/main\/java\/org\/opencv\/|\.gradle\/|app\/src\/main\/jniLibs\/|app\/\.cxx\/)/;
for (const f of files) {
  if (skip.test(f.path)) continue;
  console.log(String(f.size).padStart(8) + '  ' + f.path);
}
console.log('--- 文件总数(含跳过): ' + files.length);