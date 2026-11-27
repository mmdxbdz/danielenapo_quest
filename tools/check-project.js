// ============================================================================
// check-project.js —— 没有 JDK/Android SDK 时的"笨办法"静态检查
//
// 它不能替代编译，但能把最容易犯的低级错误挑出来：
//   1) Java 里引用的 R.id.xxx / R.layout.xxx 是否真的存在；
//   2) findViewById 赋给 MaterialButton 的控件，在 XML 里是不是 MaterialButton；
//   3) 清单里声明的 Activity 是否有对应源文件；
//   4) 自定义 View 是否提供了 (Context, AttributeSet) 构造；
//   5) 大括号/小括号是否配平；
//   6) import 的 com.cubeassist.* 类是否都存在。
//
// 运行: node tools/check-project.js
// ============================================================================
'use strict';
const fs = require('fs');
const path = require('path');

const ROOT = path.join(__dirname, '..', 'cubeassist');
const JAVA_ROOT = path.join(ROOT, 'app', 'src', 'main', 'java');
const RES_ROOT = path.join(ROOT, 'app', 'src', 'main', 'res');
const MANIFEST = path.join(ROOT, 'app', 'src', 'main', 'AndroidManifest.xml');

let problems = 0;
const fail = (msg) => { problems++; console.log('  ✗ ' + msg); };
const ok = (msg) => console.log('  ✓ ' + msg);

function walk(dir, out = []) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walk(p, out);
    else out.push(p);
  }
  return out;
}

const allFiles = fs.existsSync(JAVA_ROOT) ? walk(JAVA_ROOT) : [];
const javaFiles = allFiles.filter((f) => f.endsWith('.java'));
const xmlFiles = fs.existsSync(RES_ROOT) ? walk(RES_ROOT).filter((f) => f.endsWith('.xml')) : [];

// ---------------------------------------------------------------- 资源 id / layout
const xmlIds = new Map();   // id -> tag
const layouts = new Set();
for (const file of xmlFiles) {
  const text = fs.readFileSync(file, 'utf8');
  if (file.includes(`${path.sep}layout${path.sep}`)) {
    layouts.add(path.basename(file, '.xml'));
  }
  // 逐个元素抓 tag 和其中的 id（够用的粗解析）
  const elementRe = /<([A-Za-z0-9_.]+)\b[^>]*?>/g;
  let m;
  const ids = [...text.matchAll(/android:id="@\+id\/([A-Za-z0-9_]+)"/g)].map((x) => x[1]);
  for (const id of ids) {
    elementRe.lastIndex = 0;
    let tag = null;
    while ((m = elementRe.exec(text)) !== null) {
      const element = m[0];
      if (element.includes(`@+id/${id}"`)) { tag = m[1]; break; }
    }
    xmlIds.set(id, tag);
  }
}

// ---------------------------------------------------------------- Java 引用检查
for (const file of javaFiles) {
  const rel = path.relative(ROOT, file);
  const text = fs.readFileSync(file, 'utf8');

  // 括号配平（粗略：去掉字符串和注释后统计）
  const stripped = text
      .replace(/\/\*[\s\S]*?\*\//g, '')
      .replace(/\/\/[^\n]*/g, '')
      .replace(/"(?:\\.|[^"\\])*"/g, '""')
      .replace(/'(?:\\.|[^'\\])*'/g, "''");
  const braces = (stripped.match(/{/g) || []).length - (stripped.match(/}/g) || []).length;
  if (braces !== 0) fail(`${rel}: 大括号不配平 (${braces})`);
  const parens = (stripped.match(/\(/g) || []).length - (stripped.match(/\)/g) || []).length;
  if (parens !== 0) fail(`${rel}: 小括号不配平 (${parens})`);

  for (const m of text.matchAll(/R\.id\.([A-Za-z0-9_]+)/g)) {
    if (!xmlIds.has(m[1])) fail(`${rel}: R.id.${m[1]} 在 res/layout 里不存在`);
  }
  for (const m of text.matchAll(/R\.layout\.([A-Za-z0-9_]+)/g)) {
    if (!layouts.has(m[1])) fail(`${rel}: R.layout.${m[1]} 不存在`);
  }
  for (const m of text.matchAll(/R\.drawable\.([A-Za-z0-9_]+)/g)) {
    const p = path.join(RES_ROOT, 'drawable', m[1] + '.xml');
    if (!fs.existsSync(p)) fail(`${rel}: R.drawable.${m[1]} 不存在`);
  }

  // MaterialButton 字段 = findViewById(R.id.x) 时，XML 里必须是 MaterialButton
  for (const m of text.matchAll(/([A-Za-z0-9_]+)\s*=\s*findViewById\(R\.id\.([A-Za-z0-9_]+)\)/g)) {
    const field = m[1];
    const id = m[2];
    const decl = new RegExp(`(MaterialButton|TextView|PreviewView|CubeNetView|MoveDiagramView)\\s+${field}\\b`);
    const d = text.match(decl);
    if (!d) continue;
    const javaType = d[1];
    const tag = xmlIds.get(id);
    if (!tag) continue;
    const simpleTag = tag.split('.').pop();
    if (simpleTag !== javaType) {
      fail(`${rel}: 字段 ${field} 声明为 ${javaType}，但 XML 里 id=${id} 的控件是 <${tag}>`);
    }
  }
}

// ---------------------------------------------------------------- 自定义 View 构造
for (const file of javaFiles) {
  const text = fs.readFileSync(file, 'utf8');
  const usedInXml = [...xmlIds.values()].filter(Boolean);
  const cls = path.basename(file, '.java');
  const fqcn = 'com.cubeassist.' + (file.includes(`${path.sep}ui${path.sep}`) ? 'ui.' : 'core.') + cls;
  if (usedInXml.includes(fqcn)) {
    const hasCtor = new RegExp(`public\\s+${cls}\\s*\\(\\s*Context\\s+\\w+\\s*,\\s*AttributeSet\\s+\\w+\\s*\\)`).test(text);
    if (!hasCtor) fail(`${cls}: XML 里用到但缺少 (Context, AttributeSet) 构造`);
  }
}

// ---------------------------------------------------------------- 清单 vs 源文件
if (fs.existsSync(MANIFEST)) {
  const manifest = fs.readFileSync(MANIFEST, 'utf8');
  for (const m of manifest.matchAll(/android:name="(\.?[A-Za-z0-9_.]+)"/g)) {
    const name = m[1];
    if (!name.includes('.ui.') && !name.startsWith('.ui')) continue;
    const fqcn = name.startsWith('.') ? 'com.cubeassist' + name : name;
    const file = path.join(JAVA_ROOT, fqcn.replace(/\./g, path.sep) + '.java');
    if (!fs.existsSync(file)) fail(`AndroidManifest 声明的 ${fqcn} 没有对应源文件`);
  }
} else {
  fail('AndroidManifest.xml 不存在');
}

// ---------------------------------------------------------------- 内部 import
const classNames = new Set(javaFiles.map((f) => path.basename(f, '.java')));
for (const file of javaFiles) {
  const text = fs.readFileSync(file, 'utf8');
  for (const m of text.matchAll(/import\s+com\.cubeassist\.[A-Za-z0-9_.]*?(?:\.)([A-Za-z0-9_]+);/g)) {
    const cls = m[1];
    if (cls === 'R') continue;
    if (!classNames.has(cls)) fail(`${path.relative(ROOT, file)}: import 的 ${cls} 不存在`);
  }
}

// ---------------------------------------------------------------- 生成物检查
const movesJava = path.join(JAVA_ROOT, 'com', 'cubeassist', 'core', 'CubeMoves.java');
if (!fs.existsSync(movesJava)) fail('CubeMoves.java 缺失（先运行 tools/cube-move-tables.js）');

console.log('');
console.log(problems === 0
  ? `检查通过：${javaFiles.length} 个 Java 文件 / ${xmlFiles.length} 个 XML 文件，未发现问题。`
  : `发现 ${problems} 个问题。`);
if (problems === 0) ok('结构检查通过');
process.exit(problems === 0 ? 0 : 1);