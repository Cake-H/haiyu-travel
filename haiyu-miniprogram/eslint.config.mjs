import architecture from '../tests/architecture/eslint-flat.cjs'

const files = ['miniprogram/**/*.js']
export default [
  architecture('haiyu-miniprogram', files),
  {
    files,
    ignores: ['miniprogram/lib/api.js'],
    rules: {
      'no-restricted-properties': [
        'error',
        ...['request', 'uploadFile', 'downloadFile'].map(property => ({
          object: 'wx',
          property,
          message: '通过 miniprogram/lib/api.js 统一处理租户和会话。见 docs/architecture/LAYERS.md'
        }))
      ]
    }
  }
]
