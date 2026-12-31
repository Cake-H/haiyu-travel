'use strict'

const path = require('node:path')
const { projects, classify, consumeKnown, key, fixes } = require('./boundary.cjs')
const known = require('./known-violations.json')
const root = path.resolve(__dirname, '../..')
const help = '。见 docs/architecture/LAYERS.md'

// ESLint assigns severity per rule. Both listeners consume an independent copy
// of the exact same allowances so a repeated import is never waived twice.
function importRule(legacy) {
  return {
    meta: { type: 'problem', schema: [{ type: 'array' }] },
    create(context) {
      const file = path.relative(root, context.filename).split(path.sep).join('/')
      const entries = context.options[0].filter(row => row.file === file)
      if (legacy && !entries.length) return {}
      const accepted = new Map(entries.map(row => [key(row), row]))

      function check(node, helper = false, native = false) {
        if (!node) return
        const target = node.type === 'TemplateLiteral' && !node.expressions.length
          ? node.quasis[0].value.cooked : node.value
        if (typeof target !== 'string') return
        const edge = classify(file, target, helper ? 'helper' : 'import')
        if (!edge || edge.level === 'inspect') return
        // Bare project paths in static import/export are owned by no-restricted-imports.
        if (native && edge.rule === 'cross-project' && target.startsWith(edge.to_layer + '/')) return
        if (consumeKnown(accepted, { file, imports: target, ...edge }) !== legacy) return
        const label = legacy ? '存量依赖' : '禁止新增依赖'
        context.report({ node, message: label + ' ' + target + '，' + fixes[edge.rule] + help })
      }

      return {
        ImportDeclaration(node) {
          const helper = node.importKind === 'type' || (node.specifiers.length > 0 &&
            node.specifiers.every(s => s.importKind === 'type' || s.imported?.name === 'isCancel'))
          check(node.source, helper, true)
        },
        ExportNamedDeclaration(node) { check(node.source, false, true) },
        ExportAllDeclaration(node) { check(node.source, false, true) },
        ImportExpression(node) { check(node.source) },
        TSImportType(node) { check(node.source || node.argument?.literal, true) },
        TSExternalModuleReference(node) { check(node.expression) },
        CallExpression(node) {
          if (node.callee.type === 'Identifier' && node.callee.name === 'require') check(node.arguments[0])
        }
      }
    }
  }
}

const plugin = { rules: { boundary: importRule(false), legacy: importRule(true) } }

module.exports = function architecture(project, files) {
  // Include the baseline in rule options so ESLint's config cache sees a removal.
  const entries = known.filter(row => row.file.startsWith(project + '/'))
  const others = projects.filter(p => p !== project)
  return {
    name: 'haiyu/architecture',
    files,
    plugins: { haiyu: plugin },
    rules: {
      'no-restricted-imports': ['error', {
        patterns: [{ group: others.map(p => '/' + p + '/**'), message: fixes['cross-project'] + help }]
      }],
      'haiyu/boundary': ['error', entries],
      'haiyu/legacy': ['warn', entries]
    }
  }
}
