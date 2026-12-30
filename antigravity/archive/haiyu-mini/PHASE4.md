# 履约复核、资金与第三方回执

2026-12-17 · 本地交付与上线核对

## 依据与边界

产品总体说明书 V1.0 的能力适配、多租户、订单履约、财务和资质规则，功能清单 46–50、53–55、60–69，Web 后台与业务中台方案的第三方接入管理，以及 12 月 16–17 日复查。沿用芋道会员、后台权限、部门范围、租户和支付模块。租赁服务和企业复核控制器在同一 Spring 容器内使用原有事务管理，管理端和小程序仍为独立前端。新增 SQL 使用租户条件、唯一键、参数绑定、整数分和操作记录。未进行全项目阿里规约认证。

| 复查项 | 改动 | 主要核对位置 |
| --- | --- | --- |
| 01 | 企业人员可看六张交接凭证并稽核、登记异常责任和费用、配置还车费率。结算继续检查两次稽核和未结案事件 | RentalReviewService、MiniSettlementService、Web haiyu/review |
| 02 | 已付款变更先复核，正差额按本人和原版本生成独立支付单，负差额和退押走双审。核实收退、合同、押金、库存后才能手动生效。待变更期间禁止新签和交接 | MiniChangeService、MiniPaymentService、MiniRefundService、MiniHandoverService、pages/change |
| 03 | 门店选择车型发布合同模板、审核发票。提交响应不归档，发票回执验证金额，签约回执检查订单版本 | MiniProviderService、MiniProviderJob、ChannelReceiptService |
| 04 | 冻结回调与支付、到期冲突时生成独立补偿，密文保存授权。只有同金额解冻成功回执才能结束补偿 | ChannelReceiptService、MiniProviderJob |
| 05 | 微信 V3 解析渠道总额、实付和退款额，核对商户、应用、渠道、本地金额与原支付号。海域查单成功只防止重复交易，不能入账 | ProviderPayConfig、AbstractWxPayClient、PayOrderServiceImpl、PayRefundServiceImpl |
| 07、08、12 | 轮换强制版本、活动账号事务切换。异步申请固定租户、账号和凭据版本，OCR 与实名分别固定。历史凭据只用于已登记的回执 | ProviderAccountService、ProviderRuntime、MiniProviderService、MiniVendorHttp |
| 09 | 本地先识别许可意图，模型仅收到许可意图和已发布的 FAQ 主题。未命中转人工 | MiniTenantKnowledge |
| 10、11 | 查看通知模板不扣调用额度。按订单和渠道去重，待确认与已送达分开，短信流水必须匹配 | MiniChannelService、pages/confirm、pages/order |
| 13、14 | 新增签名回调、有限查单、人工恢复与审计。签约领取时复核版本。原厂适配和生产环境仍需按渠道验收 | MiniProviderJob、ChannelReceiptController、RentalReviewController |
| 17 | 违章数只接收非负整数，拒绝小数和溢出 | MiniChannelService.vehicle |

## 升级前

1. 备份业务库、加密文件、受控密钥。按 [README](README.md) 完成 020。停旧调度，核对旧库未完成任务、在途支付、冻结授权、消息和发票。旧申请没有足够的账号版本或渠道流水时，不能推断收件账号或自动补发。先与渠道对账并保留原处理通道，处理完成再切换。本次未为无凭据旧单制造回执。
2. 在目标业务库按顺序执行 [021_receipt.sql](sql/021_receipt.sql) 和 [022_review_menu.sql](sql/022_review_menu.sql)。确认企业运营父菜单已存在，菜单及五个按钮已生成。脚本不替企业授权。同步发布后端、企业 Web 和小程序。回滚前停新调度，保留已发请求的回调和账本，避免新旧调度并行。
3. 企业套餐及角色按需授予 haiyu:store:query、haiyu:review:query。另按职责授予 haiyu:review:operate、first、finance、configure、dispatch。门店范围复用 StoreService。渠道任务页还要求 haiyu:provider:update 和全企业部门数据权限。禁止租户代访操作。初审与复核必须为不同人员，申请人不能自审。
4. 按[第三阶段开通说明](PHASE3.md)配置凭据、主密钥和域名。轮换时传当前版本，首次传 0。已启用账号在同一事务内校验并切换。字段校验无法证明外部服务可用，先在隔离环境验证。旧版 SMS 与 NOTICE 须增加独立、高熵且不少于 32 字符的 receiptSecret。密钥和私钥不可放进小程序。微信回调旧密钥宽限期默认关闭，按商户轮换窗口显式配置。
5. 配置门店费率、阶梯取消规则和合同模板。取消费档使用距取车的完整小时数，须包含 0 小时，每 100 基点为 1%。未开通服务时不接受对应申请。支付开关默认关闭，未配置不产生模拟成功。

## 前后台操作

企业入口为「企业运营 → 履约与财务复核」。以下接口位于 /admin-api/haiyu/review，均使用认证会话。查询以 after 游标每次读 50 条。

| 操作 | 接口 | 结果 |
| --- | --- | --- |
| 门店复核 | GET list、photo，POST operate | HANDOVER 稽核，INCIDENT 结案，INVOICE 转待开票，CHANGE 复核 |
| 费用和模板 | GET configuration，POST rates、cancellation、template | 读取当前费率、规则、车型和有效模板，按门店发布 |
| 变更 | POST decline、apply | 可驳回尚未复核且没有在途资金的变更，关闭关联退款并释放退押预留。已签合同须先完成 AMEND 或 VOID，才可补款或初审退款。小程序 payment/submit 同时提交 changeRevision 和 changeNo，金额取自数据库。变更页按本人订单或授权门店查阅归档 PDF |
| 财务 | POST first、finance、refund | 双审后仅提交原路退款。待到账期间禁止再提交，失败需核对渠道 |
| 企业任务 | GET jobs，POST retry | 原版本可用且冷却结束后恢复调度。已提交任务只能查单催回执，禁止强制成功 |

## 最终回执

**微信支付和退款**走芋道原生通知入口、SDK 验签解密及 Pay 内部通知。支付核对 total 与订单金额相同、payer_total 在 0 到 total 之间，允许渠道优惠。退款核对原支付号、原总额和退款金额。海域微信查单不替代回调。租赁端内部 payment/notify、payment/refund-notify 还会反查原单。网关将内部路由限于 Pay 服务。原始渠道响应与核验来源保存在芋道渠道通知记录。若微信通知丢失，需对账并请求渠道重送，切勿人工改成成功。

**适配器异步回执**使用 HTTPS POST /app-api/haiyu/mini/channel/receipt。它是项目内归一化协议。适配器须先验原厂签名和业务归属，确认最终结果，再将下列字段签名推送。不要将厂商未转换的原始通知直接指向该接口。

- 请求头 tenant-id、X-Time、X-Signature。X-Time 为秒级 Unix 时间戳，允许偏差 300 秒。原始 UTF-8 JSON 最大 24 MiB，网关同时限流限长并禁止记录正文。使用 apiSecret，消息使用 receiptSecret。签名为 HMAC-SHA256 十六进制，待签串为字面量 callback、X-Time 和原始请求体 SHA-256 小写十六进制，三行用 LF 连接，无结尾换行。
- 公共字段 tenant、account 为整数。service、action、request 与原业务一致，reference 为渠道流水号。status 仅接受 SUCCESS 或 REJECTED。金额均为非负整数分。待签署或授权可在提交响应提供 PENDING 和 path。异步业务的同步响应即使写了 SUCCESS 也不会完成。
- 同一请求用事务行锁和原文摘要防重。接口仅在业务码 0 且 data 为 true 时确认。错误时重试必须保持原文不变并更新签名时间。冲突、错租户、错金额、错账号均须排查，不能只看 HTTP 200。
- 提交和查单共用最多 8 次调度租约，之后等待人工复核。QUERY 的 data.originalAction 标识原动作，适配器按原请求号重推原动作回执。消息不会自动重发。回调先于查单或晚于重试上限都按原请求处理。轮换前先排空未提交任务，旧版本的待提交任务不会自动换用新凭据。

| service / action | 成功回执附加字段 |
| --- | --- |
| CREDIT / SUBMIT | score、threshold、limit、untilUtc、authorization、frozenCent。untilUtc 用不带偏移量的 UTC 本地时间。迟到冻结触发 reverse:原请求号 |
| CREDIT / RELEASE 或 REVERSE | amountCent 与原授权解冻金额一致。REVERSE 为迟到授权补偿 |
| SIGN / SUBMIT | pdf 为已签 PDF 的 Base64 |
| SIGN / AMEND 或 VOID | changeNo、contractRef、amountCent 为差额绝对值、pdf 为补充协议或解约凭证 |
| INVOICE / SUBMIT | pdf、invoiceCode、amountCent |
| SMS 或 NOTICE / MESSAGE | delivery 必须为 DELIVERED。SMS 的 reference 必须为发送时返回的短信流水，可省略 request 由流水定位。订阅消息需用 NOTICE:订单号 关联。没有可信送达证据则保留待确认 |

OCR 与实名、地图、车型、违章、定位等同步查询使用第三方实际结果。证件还须本人确认。没有原厂异步送达能力的消息不能用接口受理代替送达。缺失回调、厂商拒绝解冻、历史任务的账号版本不可用或金额冲突时，运营须核对原厂记录，复核页不会提供强制入账按钮。

## 验收范围

隔离 MySQL 覆盖支付与退款重复通知、双人审批、变更、交接稽核、费率、合同、开票、冻结补偿和消息送达。Spring Boot 临时服务验证权限、门店列表、配置回读、轮换、会员和员工流程。外部渠道由测试替身提供，本地通过不代表真实签章、微信到账或短信送达。

本次未开通真实商户或发布生产。第 06 项合作方开放平台的 32 条路径属于独立鉴权和业务授权范围，未将小程序接口直接对外开放。第 13 项七类原厂转换、厂商验签服务部署、月预算和灰度发布仍未验收。第 15、16 项报表问题不在本轮改动范围。

## 复测记录与复跑入口

| 本地检查 | 结果与限制 |
| --- | --- |
| 芋道 Pay 定向单测 | 支付订单 73、退款 76、通知 21，共 170 项通过。覆盖查单不能提前记成功、总额错误、退款额错误。未使用真实证书或银行卡 |
| 海域定向回归 | 16 项通过，构建成功。MySQL 临时实例重复执行 018 至 021。复测正差额补收、重复通知、取消驳回后重新申请、合同变更 PDF 归档和读取、错误发票金额、20,000 分迟到冻结和补偿、短信流水不符 |
| 本机 HTTP | 临时 MySQL、Redis、Spring Boot。五类工作列表、配置回读、轮换和会员下单通过。模拟已受理的通知，验证查看模板不扣额、轮换后新密钥不可签旧单、受理不能代替送达、重复送达幂等及会员隔离 |
| 管理端 | 复核页与第三方配置页 ESLint 无报错，生产构建通过。全量 vue-tsc 仍有 19 项 AJReport 错误 |
| 小程序 | Node 测试 12 项通过，所有 JS 语法检查、WXML 和 WXSS 编译通过。未做微信真机支付与授权 |

以下命令从项目根目录执行。需本地安装 JDK 17、Maven、MySQL、Redis、Python 和 Node，并已有离线依赖。第二条会打包供第三条临时服务使用。

```powershell
mvn -o -f haiyu-backend/pom.xml -pl :yudao-module-pay -am "-Dtest=PayOrderServiceTest,PayRefundServiceTest,PayNotifyServiceImplUnitTest" "-Dsurefire.failIfNoSpecifiedTests=false" test
python -B haiyu-backend/yudao-module-haiyu-mini/scripts/test_mysql.py
python -B haiyu-backend/yudao-module-haiyu-mini/scripts/preview.py --check
node --test haiyu-miniprogram/tests/*.test.js
```

未复跑原始报告的全部 346 次 HTTP 请求。正式验收还需用真实商户覆盖优惠支付、退款、丢失回调和重送，检查资金账、微信交易单及原厂结算单一致。签约、开票、免押和消息应逐家核对原厂流水、授权、文件或投递凭证。
