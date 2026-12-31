'use strict'

const test = require('node:test')
const assert = require('node:assert/strict')
const { scriptImports, javaImports, classify, compare } = require('./boundary.cjs')

const web = 'haiyu-admin-web/src/views/haiyu/store/index.vue'
const mini = 'haiyu-miniprogram/miniprogram'
const business = 'haiyu-backend/yudao-module-haiyu/src/main/java/cn/iocoder/yudao/module/haiyu/'
function edges(file, source) {
  const results = []
  scriptImports(file, source, (target, line, kind) => {
    const edge = classify(file, target, kind)
    if (edge) results.push({ file, imports: target, line, ...edge })
  })
  return results
}

test('Vue script/setup, re-export and literal dynamic import preserve SFC lines', () => {
  const source = [
    '<template><div>import x from "axios"</div></template>',
    '<script lang="ts">',
    'export { x } from "@/config/axios"',
    '</script>',
    '<script setup lang="ts">',
    '// require("axios")',
    'const lazy = () => import("../../../../../haiyu-report-goview/src/api/http")',
    '</script>'
  ].join('\n')
  const hits = edges(web, source)
  assert.deepEqual(hits.map(e => [e.rule, e.line]), [['view-to-client', 3], ['cross-project', 7]])
})

test('aliases, relative paths, side effects and import types resolve independently of platform', () => {
  const api = 'haiyu-report-goview/src/api/index.ts'
  const hits = edges(api, [
    'import type { A } from "@/views/shared"',
    'export * from "../views/page"',
    'import "haiyu-admin-web/src/store"',
    'type B = import("../../..//haiyu-miniprogram/miniprogram/lib/api").B'
  ].join('\n'))
  assert.deepEqual(hits.map(e => e.rule), ['api-to-view', 'api-to-view', 'cross-project', 'cross-project'])
  assert.equal(classify(api, '@/api/http'), undefined)
})

test('cancellation and type helpers do not mean a page creates a second client', () => {
  const view = 'haiyu-admin-web/src/views/demo.ts'
  const hits = edges(view, 'import { isCancel as cancelled } from "axios"; import type { Axios } from "axios"; import axios from "axios"')
  assert.deepEqual(hits.map(e => e.rule), ['raw-axios'])
})

test('mini network adapter is allowed, lib cannot load a page through require', () => {
  const hits = edges(mini + '/lib/trip.js', 'wx.request({}); require("../pages/home/index"); wx.uploadFile({})')
  assert.deepEqual(hits.map(e => e.rule), ['wx-network', 'lib-to-page', 'wx-network'])
  assert.deepEqual(edges(mini + '/lib/api.js', 'wx.downloadFile({})'), [])
  assert.equal(classify(mini + '/pages/home/index.js', '../../../../haiyu-admin-web/src/api').level, 'error')
})

test('Java static imports retain line numbers, comments and same-module query VO stay out', () => {
  const imports = []
  javaImports('/* import x.Y; */\nimport static cn.iocoder.yudao.module.haiyu.service.rental.RentalCatalog.require;\n// import x.Y;',
    (target, line) => imports.push([target, line]))
  assert.equal(imports.length, 1)
  assert.equal(imports[0][1], 2)
  assert.equal(classify(business + 'api/Test.java', imports[0][0]).rule, 'api-to-impl')
  assert.equal(classify(business + 'dal/mysql/StoreMapper.java',
    'cn.iocoder.yudao.module.haiyu.controller.admin.store.vo.StorePageReqVO'), undefined)
  assert.equal(classify(business + 'service/Test.java',
    'cn.iocoder.yudao.module.haiyu.service.mini.customer.Test').rule, 'core-to-mini')
  assert.equal(classify('haiyu-backend/yudao-module-system/src/main/java/Example.java',
    'cn.iocoder.yudao.module.haiyu.api.rental.Test').rule, 'native-to-business')
})

test('malformed scripts fail instead of silently lowering coverage', () => {
  assert.throws(() => edges(web, '<script setup lang="ts">const x = ;</script>'))
})

test('Mini finance stays mandatory even when another Mini area has a review entry', () => {
  const adapter = business.replace('yudao-module-haiyu/', 'yudao-module-haiyu-mini/')
  const dep = 'cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime'
  assert.equal(classify(adapter + 'service/mini/customer/Test.java', dep).level, 'review')
  assert.equal(classify(adapter + 'service/mini/finance/Test.java', dep).level, 'error')
  assert.equal(classify(adapter + 'service/mini/finance/Test.java',
    'cn.iocoder.yudao.module.haiyu.api.finance.RentalPaymentApi'), undefined)
})

const edge = {file: web, line: 8, imports: '@/config/axios', ...classify(web, '@/config/axios')}
const known = { ...edge, reason: 'existing dependency' }

test('ratchet checks identity, ignores line shifts, catches duplicate edges, additions and stale entries', () => {
  assert.deepEqual(compare([{ ...edge, line: 10 }], [known], [known]), { errors: [], reviews: [] })
  assert.equal(compare([edge, edge], [known], [known]).reviews.length, 1)
  assert.equal(compare([edge], [known], []).errors.length, 1)
  assert.equal(compare([edge], [known, known], [known]).errors.length, 1)
  assert.equal(compare([], [known], [known]).errors.length, 1)
  assert.equal(compare([{ ...edge, file: 'new.vue' }], [known], [known]).reviews.length, 1)
  assert.deepEqual(compare([], [], [known]), { errors: [], reviews: [] })
})

test('hard rules cannot be bypassed by baseline entries', () => {
  const failure = compare([{ ...edge, level: 'error' }], [known], [known])
  assert.match(failure.errors[0], /VIOLATION: .*:8 imports .*See docs\/architecture\/LAYERS.md/)
})
