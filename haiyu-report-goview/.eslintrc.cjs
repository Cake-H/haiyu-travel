// Keep ESLint 8's CommonJS configuration explicit in this ESM package.
const crossProject = {
  group: ['**/haiyu-admin-web/**', '**/haiyu-backend/**', '**/haiyu-miniprogram/**'],
  message: '通过公开接口交互，避免引用其他工程源码。见 docs/architecture/LAYERS.md'
}

module.exports = {
  root: true,
  parser: 'vue-eslint-parser',
  globals: {
    postMessage: true
  },
  parserOptions: {
    parser: '@typescript-eslint/parser',
    sourceType: 'module',
    ecmaFeatures: {
      jsx: true,
      tsx: true
    }
  },
  env: {
    node: true,
    // The Follow config only works with eslint-plugin-vue v8.0.0+
    'vue/setup-compiler-macros': true
  },
  extends: ['plugin:vue/vue3-essential', 'eslint:recommended'],
  overrides: [
    {
      files: ['src/api/**/*.{js,jsx,ts,tsx,vue}'],
      rules: {
        'no-restricted-imports': ['error', {
          patterns: [crossProject, {
            group: ['**/views/**'],
            message: '把共享类型或常量移出 views，避免 API 依赖页面。见 docs/architecture/LAYERS.md'
          }]
        }]
      }
    },
    {
      files: ['src/views/**/*.{js,jsx,ts,tsx,vue}'],
      rules: {
        'no-restricted-syntax': ['error', {
          selector: "ImportDeclaration[source.value='axios']:not([importKind='type']) > :matches(ImportDefaultSpecifier, ImportNamespaceSpecifier, ImportSpecifier:not([importKind='type']):not([imported.name='isCancel'])), CallExpression[callee.name='require'][arguments.0.value='axios'], ImportExpression[source.value='axios']",
          message: '页面使用 GoView 的 src/api/http.ts，保留类型和 isCancel 辅助导入。见 docs/architecture/LAYERS.md'
        }]
      }
    }
  ],
  rules: {
    'no-restricted-imports': ['error', { patterns: [crossProject] }],
    'no-console': process.env.NODE_ENV === 'production' ? 'warn' : 'off',
    'no-debugger': process.env.NODE_ENV === 'production' ? 'warn' : 'off',
    'no-unused-vars': 'off',
    'vue/no-unused-vars': 'off',
    'vue/multi-word-component-names': 'off',
    'vue/valid-template-root': 'off',
    'vue/no-mutating-props': 'off'
  }
}
