'use strict'

const fs = require('node:fs')
const path = require('node:path')
const { execFileSync } = require('node:child_process')
const { createRequire } = require('node:module')

const root = path.resolve(__dirname, '../..')
const webRequire = createRequire(path.join(root, 'haiyu-admin-web/package.json'))
const ts = webRequire('typescript')
const { parse } = webRequire('vue/compiler-sfc')
const projects = ['haiyu-backend', 'haiyu-admin-web', 'haiyu-miniprogram', 'haiyu-report-goview']
const [backend, admin, mini, go] = projects
const core = backend + '/yudao-module-haiyu/'
const adapter = backend + '/yudao-module-haiyu-mini/'

function javaImports(text, emit) {
  // Remove comments and literals, keeping offsets for line numbers.
  const clean = text.replace(/\/\*[\s\S]*?\*\/|\/\/[^\n]*|"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'/g,
    s => s.replace(/[^\n]/g, ' '))
  const pattern = /\bimport\s+(?:static\s+)?([\w$]+(?:\s*\.\s*[\w$*]+)+)\s*;/g
  for (const match of clean.matchAll(pattern)) {
    emit(match[1].replace(/\s/g, ''), clean.slice(0, match.index).split('\n').length)
  }
}

function scriptImports(file, text, emit) {
  function script(source, offset, name) {
    const tree = ts.createSourceFile(name, source, ts.ScriptTarget.Latest, false)
    if (tree.parseDiagnostics.length) {
      const e = tree.parseDiagnostics[0]
      throw Error(file + ':' + line(e.start) + ' ' + ts.flattenDiagnosticMessageText(e.messageText, ' '))
    }
    function line(pos) { return offset + 1 + tree.getLineAndCharacterOfPosition(pos).line }
    function visit(node) {
      let spec
      if (ts.isImportDeclaration(node) || ts.isExportDeclaration(node)) spec = node.moduleSpecifier
      if (ts.isExternalModuleReference(node)) spec = node.expression
      if (ts.isImportTypeNode(node)) spec = node.argument.literal
      if (ts.isCallExpression(node)) {
        const fn = node.expression
        if (fn.kind === ts.SyntaxKind.ImportKeyword || (ts.isIdentifier(fn) && fn.text === 'require')) {
          spec = node.arguments[0]
        }
        if (ts.isPropertyAccessExpression(fn) && ts.isIdentifier(fn.expression) &&
            fn.expression.text === 'wx' && ['request', 'uploadFile', 'downloadFile'].includes(fn.name.text)) {
          emit('wx.' + fn.name.text, line(fn.getStart(tree)), 'network')
        }
      }
      if (spec && ts.isStringLiteralLike(spec)) {
        // isCancel and type-only imports do not open a second HTTP client.
        const clause = ts.isImportDeclaration(node) && node.importClause
        const bindings = clause && clause.namedBindings
        const helper = clause && (clause.isTypeOnly || (!clause.name && bindings &&
          ts.isNamedImports(bindings) && bindings.elements.every(e =>
            e.isTypeOnly || (e.propertyName || e.name).text === 'isCancel')))
        emit(spec.text, line(spec.getStart(tree)), helper ? 'helper' : 'import')
      }
      ts.forEachChild(node, visit)
    }
    visit(tree)
  }
  if (!file.endsWith('.vue')) return script(text, 0, file)
  const { descriptor, errors } = parse(text, { filename: file, sourceMap: false })
  if (errors.length) throw Error(file + ' ' + errors[0].message)
  for (const block of [descriptor.script, descriptor.scriptSetup]) {
    if (!block) continue
    if (block.src) emit(block.src, block.loc.start.line)
    script(block.content, block.loc.start.line - 1, file + '.' + (block.lang || 'js'))
  }
}

function resolve(file, target) {
  const project = file.split('/')[0]
  if (target.startsWith('/#/')) return path.posix.join(project, 'types', target.slice(3))
  const name = target.replace(/[?#].*$/, '').replaceAll('\\', '/')
  if (name.startsWith('.')) return path.posix.normalize(path.posix.join(path.posix.dirname(file), name))
  if (name.startsWith('@/')) return path.posix.join(project, 'src', name.slice(2))
  if (name.startsWith('/src/') || name.startsWith('src/')) return path.posix.join(project, name)
  if (name.startsWith('/') && projects.includes(name.split('/')[1])) return path.posix.normalize(name.slice(1))
  if (name.startsWith('/') && project === mini) return path.posix.join(mini, 'miniprogram', name.slice(1))
  return path.posix.normalize(name.replace(/^\//, ''))
}

// The existing JUnit suite owns SQL, permission, documentation and intra-domain rules.
function classify(file, target, kind) {
  const project = file.split('/')[0]
  const rule = (name, from, to, level = 'error') => ({ rule: name, from_layer: from, to_layer: to, level })
  const note = (name, from, to) => rule(name, from, to, 'review')
  if (file.endsWith('.java')) {
    if (!file.includes('/src/main/java/') || !target.startsWith('cn.iocoder.yudao.module.')) return
    const mod = target.replace(/^cn\.iocoder\.yudao\.module\./, '')
    const local = mod.startsWith('haiyu.')
    const coreFile = file.startsWith(core)
    const miniFile = file.startsWith(adapter)
    if (!coreFile && !miniFile) {
      if (local && !file.startsWith(backend + '/yudao-server/')) return rule('native-to-business', 'native', 'haiyu')
      return
    }
    if (coreFile && /^haiyu\.(service\.mini|controller\.app\.mini)\./.test(mod)) {
      return rule('core-to-mini', 'core', 'mini')
    }
    // Give source locations before Maven runs the broader ArchitectureTest assertions.
    if (miniFile && /^haiyu\.dal\.mysql\./.test(mod)) return rule('mini-mapper', 'mini', 'core mapper')
    if (file.endsWith('Controller.java') && mod.includes('.dal.mysql.')) {
      return rule('controller-mapper', 'controller', 'mapper')
    }
    if (file.includes('/module/haiyu/dal/') && mod.startsWith('haiyu.service.')) {
      return rule('dal-service', 'dal', 'service')
    }
    if (miniFile && file.includes('/service/mini/finance/') && /^pay\.(service|dal|framework)\./.test(mod)) {
      return rule('mini-pay', 'mini finance', 'Pay implementation')
    }
    if (file.includes('/module/haiyu/api/') && /^haiyu\.(controller|dal|service)\./.test(mod)) {
      return rule('api-to-impl', 'api', 'implementation')
    }
    if (miniFile && /^haiyu\.service\.(?!mini\.)/.test(mod)) {
      if (file.includes('/service/mini/finance/')) return rule('mini-finance', 'mini finance', 'core service')
      return note('mini-to-service', 'mini', 'core service')
    }
    if (!local && /^\w+\.(dal|service|controller)\./.test(mod)) {
      return rule('native-internals', miniFile ? 'mini' : 'core', 'native internals', 'inspect')
    }
    return
  }
  const dest = resolve(file, target)
  const other = dest.split('/')[0]
  if (projects.includes(other) && other !== project) return rule('cross-project', project, other)
  if (project === mini && file.startsWith(mini + '/miniprogram/')) {
    if (file.startsWith(mini + '/miniprogram/lib/') && dest.startsWith(mini + '/miniprogram/pages/')) {
      return rule('lib-to-page', 'lib', 'pages')
    }
    if (kind === 'network' && file !== mini + '/miniprogram/lib/api.js') {
      return note('wx-network', 'mini', 'wx network')
    }
  }
  if (project !== admin && project !== go) return
  const src = project + '/src/'
  if (file.startsWith(src + 'api/') && dest.startsWith(src + 'views/')) {
    return note('api-to-view', 'api', 'views')
  }
  if (file.startsWith(admin + '/src/views/haiyu/') &&
      (dest === admin + '/src/config/axios' || dest.startsWith(admin + '/src/config/axios/'))) {
    return note('view-to-client', 'haiyu view', 'axios wrapper')
  }
  if (kind !== 'helper' && target === 'axios' && file.startsWith(src + 'views/')) return note('raw-axios', 'view', 'axios')
}

function scan() {
  const stats = Object.fromEntries(projects.map(p => [p, { files: 0, imports: 0 }]))
  const results = []
  const failures = []
  const files = execFileSync('git', ['ls-files', '-z', '--cached', '--others', '--exclude-standard', '--', ...projects],
    { cwd: root, encoding: 'utf8', maxBuffer: 32 * 1024 * 1024 }).split('\0')
  for (const file of [...new Set(files)].sort()) {
    if (!/\.(?:java|[cm]?[jt]sx?|vue)$/.test(file)) continue
    const absolute = path.join(root, file)
    if (!fs.existsSync(absolute)) continue // deleted in working tree
    const count = stats[file.split('/')[0]]
    const text = fs.readFileSync(absolute, 'utf8')
    count.files++
    const emit = (target, line, kind) => {
      if (kind !== 'network') count.imports++
      const finding = classify(file, target, kind)
      if (finding) results.push({ file, line, imports: target, ...finding })
    }
    try {
      if (file.endsWith('.java')) javaImports(text, emit)
      else scriptImports(file, text, emit)
    } catch (e) { failures.push(e.message) }
  }
  for (const project of projects) {
    if (!stats[project].files || !stats[project].imports) failures.push('No source or imports for ' + project)
  }
  return {stats, results, failures}
}

const baselinePath = 'tests/architecture/known-violations.json'
const key = item => JSON.stringify([item.file, item.imports])
const fixes = {
  'mini-mapper': '通过海域核心 API 访问数据，禁止 Mini 直接引用 Mapper',
  'controller-mapper': '由 Controller 调用 Service，在服务中使用 Mapper',
  'dal-service': '让 Mapper 返回数据，把业务判断移回 Service',
  'mini-pay': '改用 Pay 公开 API 和海域 finance API',
  'native-to-business': '由原生模块定义扩展点，海域侧实现',
  'core-to-mini': '将共享逻辑移到核心，Mini 调用公开 API',
  'api-to-impl': '提取接口 DTO，移除实现层引用',
  'cross-project': '通过公开接口交互，避免引用其他工程源码',
  'lib-to-page': '由页面调用 lib，公共逻辑移入 lib',
  'view-to-client': '使用 src/api/haiyu 下的领域 API',
  'api-to-view': '把共享常量移到独立模块',
  'mini-to-service': '优先使用核心 API，辅助校验单独提取',
  'mini-finance': 'Mini 财务编排使用海域 finance API，检查 ArchitectureTest',
  'wx-network': '复用 lib/api.js',
  'raw-axios': '复用本工程请求封装'
}

// Consume at most one occurrence, independent of line numbers and import order.
function consumeKnown(accepted, item) {
  const id = key(item)
  const old = accepted.get(id)
  if (item.level !== 'review' || !old || old.rule !== item.rule ||
      old.from_layer !== item.from_layer || old.to_layer !== item.to_layer) return false
  return accepted.delete(id)
}

function compare(results, known, previous, warn = () => {}) {
  const errors = [], reviews = [], accepted = new Map()
  const allowed = previous && new Set(previous.map(key))
  for (const item of known) {
    const id = key(item)
    if (!item.reason?.trim() || !Number.isInteger(item.line) || item.line < 1 ||
        !item.file || !item.imports || !item.from_layer || !item.to_layer || !item.rule ||
        accepted.has(id) || (allowed && !allowed.has(id))) {
      errors.push('Invalid, duplicate or expanded baseline: ' + id + ' — restore the approved entry or remove it. See tests/architecture/README.md')
    }
    accepted.set(id, item)
  }
  for (const item of results) {
    if (item.level === 'inspect') continue
    if (consumeKnown(accepted, item)) {
      warn(item)
      continue
    }
    const report = 'VIOLATION: ' + item.file + ':' + item.line + ' imports ' + item.imports +
      ' — ' + item.from_layer + ' cannot import ' + item.to_layer +
      '. See docs/architecture/LAYERS.md. ' + fixes[item.rule]
    if (item.level === 'error') errors.push(report)
    else reviews.push('REVIEW ' + report)
  }
  for (const item of accepted.values()) {
    errors.push('Stale baseline, remove fixed entry: ' + item.file + ' -> ' + item.imports)
  }
  return {errors, reviews}
}

function readPrevious(ref) {
  const git = args => execFileSync('git', args, { cwd: root, encoding: 'utf8' })
  const hash = git(['rev-parse', '--verify', '--end-of-options', ref + '^{commit}']).trim()
  if (!git(['ls-tree', '--name-only', hash, '--', baselinePath]).trim()) return null
  return JSON.parse(git(['show', hash + ':' + baselinePath]))
}

function main() {
  const {stats, results, failures} = scan()
  console.table(stats)
  const known = JSON.parse(fs.readFileSync(path.join(root, baselinePath), 'utf8'))
  const ref = process.env.HARNESS_BASE || 'HEAD'
  const previous = readPrevious(ref)
  if (!previous) console.log('No baseline in ' + ref + ' yet. Reviewing initial file against current sources.')
  const lint = process.argv.includes('--lint')
  const {errors, reviews} = compare(results, known, previous, item => {
    if (lint) console.warn('WARN ' + item.file + ':' + item.line + ' [' + item.rule + '] ' +
      item.imports + ' — ' + fixes[item.rule] + '。见 docs/architecture/LAYERS.md')
  })
  const inspect = results.filter(r => r.level === 'inspect')
  if (process.argv.includes('--list')) {
    for (const r of results) console.log(r.level, r.rule, r.file + ':' + r.line, r.imports)
  }
  for (const message of failures) console.error(message + ' — check source syntax and project paths. See tests/architecture/README.md')
  for (const message of errors) console.error(message)
  for (const message of reviews) console.error(lint ? message.replace(/^REVIEW /, 'ERROR ') : message)
  console.log('Static: parse failures %d, errors %d, review edges %d, new reviews %d, native SPI candidates %d',
    failures.length, errors.length, results.length - inspect.length - results.filter(r => r.level === 'error').length,
    reviews.length, inspect.length)
  if (errors.length || failures.length || (reviews.length && (lint || process.argv.includes('--strict-review')))) {
    process.exitCode = 1
  }
}

module.exports = { javaImports, scriptImports, classify, compare, fixes, key, consumeKnown, projects }
if (require.main === module) main()
