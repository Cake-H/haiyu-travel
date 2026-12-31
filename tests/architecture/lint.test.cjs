'use strict'

const test = require('node:test')
const assert = require('node:assert/strict')
const path = require('node:path')
const { createRequire } = require('node:module')
const { classify, compare } = require('./boundary.cjs')
const known = require('./known-violations.json')

const root = path.resolve(__dirname, '../..')
const web = 'haiyu-admin-web'
const go = 'haiyu-report-goview'
const mini = 'haiyu-miniprogram'

function engine(project) {
  const owner = project === mini ? web : project
  const { ESLint } = createRequire(path.join(root, owner, 'package.json'))('eslint')
  const cwd = path.join(root, project)
  const eslint = new ESLint({ cwd, cache: false })
  return async (name, source) => {
    const [result] = await eslint.lintText(source, { filePath: path.join(cwd, name) })
    const messages = result.messages
    assert.deepEqual(messages.filter(m => m.fatal || !m.ruleId), [])
    const hits = messages.filter(m => /^(haiyu\/|no-restricted-)/.test(m.ruleId))
    for (const hit of hits) assert.match(hit.message, /docs\/architecture\/LAYERS\.md/)
    return hits.map(m => m.severity)
  }
}

const adminLint = engine(web)
const goLint = engine(go)
const miniLint = engine(mini)

// Once a baseline entry is removed, the same fixture should become an error.
function initialSeverity(file, imports) {
  return known.some(row => row.file === web + '/' + file && row.imports === imports) ? 1 : 2
}

test('admin: one exact legacy edge warns, new paths and repeated imports in that file fail', async () => {
  const file = 'src/api/ai1/creation/ppt/index.ts'
  const source = [
    '// line offset',
    'import { A } from "@/views/ai1/utils/constants"',
    'import { B } from "@/views/ai1/utils/constants"',
    'export { C } from "@/views/new/constants"',
    'const load = () => import("../../../../views/new/index.vue")'
  ].join('\n')
  const first = initialSeverity(file, '@/views/ai1/utils/constants')
  assert.deepEqual(await adminLint(file, source), [first, 2, 2, 2])
  assert.deepEqual(await adminLint('src/api/haiyu/future/demo/index.ts', source), [2, 2, 2, 2])
})

test('admin: Vue setup, template literal require, relative path, Axios helper and type imports', async () => {
  const source = [
    '<script setup lang="ts">',
    'import request from "@/config/axios"',
    'import type { AxiosResponse } from "axios"',
    'import { isCancel as cancel } from "axios"',
    'import axios from "axios"',
    'const b = require(`../../../config/axios/index`)',
    'import * as Store from "@/api/haiyu/store"',
    '</script>'
  ].join('\n')
  const file = 'src/views/haiyu/provider/index.vue'
  assert.deepEqual(await adminLint(file, source), [initialSeverity(file, '@/config/axios'), 2, 2])
  assert.deepEqual(await adminLint('src/views/haiyu/future/index.vue', source), [2, 2, 2])
})

test('admin: cross-project named and relative imports are blocked', async () => {
  assert.deepEqual(await adminLint('src/api/test.ts',
    'import "haiyu-report-goview/src/api/http"\nimport "../../../haiyu-miniprogram/miniprogram/lib/api"'), [2, 2])
})

test('mini: centralize networking, keep pages out of lib, allow adapter', async () => {
  const calls = 'wx.request({}); wx.uploadFile({}); wx.downloadFile({})'
  assert.deepEqual(await miniLint('miniprogram/lib/api.js', calls), [])
  assert.deepEqual(await miniLint('miniprogram/pages/demo/index.js', calls), [2, 2, 2])
  assert.deepEqual(await miniLint('miniprogram/lib/trip.js',
    'require("../pages/detail/index"); require("./api"); require("../../../haiyu-admin-web/src/store")'), [2, 2])
})

test('GoView: API must not import views or another project', async () => {
  assert.deepEqual(await goLint('src/api/demo.ts',
    'import "@/views/a"\nexport * from "../views/test"\nimport "../../../haiyu-admin-web/src/api/foo"'), [2, 2, 2])
})

test('GoView: type and isCancel are permitted, direct clients are blocked', async () => {
  assert.deepEqual(await goLint('src/views/demo.vue',
    '<script setup lang="ts">\nimport type { X } from "axios"\nimport { isCancel } from "axios"\nimport axios from "axios"\nconst a = require("axios")\n</script>'), [2, 2])
})

test('backend: baseline matches only the first occurrence. No exemptions for hard dependencies', () => {
  const entry = {
    file: 'haiyu-backend/yudao-module-haiyu-mini/src/main/java/cn/iocoder/yudao/module/haiyu/service/mini/customer/Test.java',
    line: 5, imports: 'cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime',
    rule: 'mini-to-service', from_layer: 'mini', to_layer: 'core service', reason: 'test fixture'
  }
  const item = { ...entry, ...classify(entry.file, entry.imports) }
  const warnings = []
  const diff = compare([item, item], [entry], [entry], row => warnings.push(row))
  assert.equal(warnings.length, 1)
  assert.equal(diff.reviews.length, 1)
  const prefix = 'cn.iocoder.yudao.module.haiyu.'
  const mapper = prefix + 'dal.mysql.store.StoreMapper'
  assert.equal(classify(entry.file, mapper).level, 'error')
  const base = 'haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/'
  assert.equal(classify(base + 'controller/admin/TestController.java', mapper).rule, 'controller-mapper')
  assert.equal(classify(base + 'dal/mysql/Test.java', prefix + 'service.store.StoreService').rule, 'dal-service')
  assert.equal(classify(base + 'service/store/Test.java', mapper), undefined)
})
