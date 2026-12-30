# 第三阶段 · 企业第三方接入

本阶段对应总体需求 2.2 能力适配层、2.5 多租户隔离、3.5 订单履约、财务与客户资质规则，功能与接口台账 14–16、21、22、27、41、49、50、60–63、69，以及《Web 后台与业务中台开发方案》“第三方接入管理”。沿用芋道权限、部门范围、会员、支付、短信、租户框架及海域 002、004、005 的授权和加密版本。不改变 C 端与店铺共用小程序、个人页按权限展示入口的规则。

## 开通顺序

1. 二期库先备份，在对应业务库执行 [020_integrations.sql](sql/020_integrations.sql)。当前版本还需要执行 [021 和 022](PHASE4.md)。脚本只增建企业操作记录、任务租约和租户微信绑定。新库先按 [README](README.md) 导入芋道和海域前置脚本。生产与联调使用独立数据库、Redis、文件目录和主密钥。现有系统社交绑定不含可靠的租户与 AppID 组合，本次不自动导入。原会员重新授权手机号后可绑定本企业微信。
2. 服务端使用 [haiyu-mini profile](src/main/resources/application-haiyu-mini.yaml)。由运维用 HAIYU_PROVIDER_KEY_FILE 指向 32 字节随机二进制主密钥文件，只授服务身份读取权。已有库沿用原文件，不可随意覆盖。仅备份数据库无法恢复凭据。隐私、取送车和文件密钥另行注入。开发沿用 ProviderVault，生产需通过受控密钥服务挂载并建立密钥备份、轮换与访问审计。本次未实现云 KMS 自动轮换。
3. 平台所有者在「平台运营总览」按企业、供应商授权和设定每日额度。企业套餐和角色需包含「企业运营 / 第三方接入」及对应的 haiyu:provider:query、create、update 权限。租户由认证会话与租户上下文共同确认，跨租户代访禁止管理和取密。
4. 企业在「第三方接入」选择服务，绑定内部账号，填入字段并保存。所有凭据字段随版本一起加密，只能整组替换。私钥可从本机 PEM 文件读入表单。记录中可查最近 50 条操作。旧版短信和 GPT 账号需补充签名或模型 ID 后重新发布。校验时短信查询模板，GPT 查询模型目录，其他能力只校验本地字段和绑定，连通性需单独联调。账号启用时复核，适配服务还需有部署端点。同企业同类型只允许一个活动账号。轮换必须提交当前版本。启用中的账号在同一事务校验并切换，校验失败回滚。涉及在途交易时应安排切换时间。
5. 启用 MINI 后再配置 NOTICE 和 PAY，三者使用一致的 AppID。MINI、PAY 和 ALIPAY 绑定后不允许轮换时更换应用或商户身份。企业页面不保存回调域名，不允许填入任意外呼网址。小程序工程 [project.config.json](../../haiyu-miniprogram/project.config.json) 的 AppID、[config.js](../../haiyu-miniprogram/miniprogram/config.js) 的租户号及 HTTPS 网关仍是构建参数。微信平台须完成资质、域名、隐私与跳转配置。
6. 生产支付使用 HAIYU_PAY_CALLBACK_BASE_URL 作为微信通知公网根地址，HAIYU_PROVIDER_NOTIFY_BASE 是 Pay 调用租赁通知的 HTTPS 根地址，不带路径或末尾斜杠。应用内部通知路径为 /app-api/haiyu/mini/payment/notify 与 /refund-notify，网关限制为 Pay 服务访问。先核对 wx_lite 商户、公钥、证书、旧订单和回调，再由部署设置 HAIYU_PAY_TRANSACTIONS_ENABLED=true。原支付模块的明文商户维护开关保持关闭。老渠道含已有配置时阻止覆盖，须另行迁移。可按需设置 haiyu.provider.callback-grace-minutes，默认 0，最多 1440 分钟。只在当前渠道已启用、微信支付或退款回调解析失败、同租户同商户同应用、上一版曾启用时尝试旧版。禁用和撤权均停止取密。旧版不能发起交易，凭据泄露时不开兼容窗口。

## 能力与调用边界

| 企业配置 | 已实现的业务路径 | 联调依赖 |
| --- | --- | --- |
| MINI、NOTICE | 微信手机号、登录和静默恢复按企业取密，Redis 前缀含租户、账号及版本。只保存租户、应用账号、会员及 OpenID 的关联。确认订单可勾选微信订阅，拒绝仍可下单。 | 芋道 JustAuth 与 WxJava，订单号单字段模板 |
| PAY、ALIPAY | 芋道支付渠道仅存占位配置，按渠道所属租户构造独立客户端。微信小程序复用下单、回调、查单、分账与退款。支付宝提供芋道 alipay_wap 渠道配置。 | 均需商户资质。微信小程序只发起微信支付，未增加支付宝 H5 收银页面 |
| OCR、IDENTITY | 四面图片由后台读取，身份证、驾驶证主页及副页比对后调用实名二要素，核验结果仍须本人确认。 | [腾讯云身份证识别](https://cloud.tencent.com/document/product/866/33524)、[驾驶证识别](https://cloud.tencent.com/document/product/866/36213)、[实名核验](https://cloud.tencent.com/document/api/1007/33188/)，分别开通 OCR 与实名权限 |
| SMS | 确认页由本人选择短信提醒。复用芋道腾讯云或阿里云客户端，只能发往当前会员手机，订单号由后台核对。 | 腾讯 SecretId 与 SDKAppID 以空格分隔，阿里模板变量 orderNo。每单每种提醒只尝试一次，失败不回滚订单，必须配置独立回执密钥和送达适配器，详见[回执协议](PHASE4.md) |
| GPT | 本地问答优先，未命中时模型只选择已发布的门店 FAQ 下标。无可用答案转人工。 | OpenAI 模型和授权，问题中含数字或 @ 时跳过模型。外发内容限固定意图词和已发布主题。企业开启前需评估外部文本处理和隐私告知 |
| MAP | 已登录会员选择配送地址时服务端逆地址解析，失败使用原选点地址，配送范围和费用仍由本地规则复核。 | 腾讯位置服务 WebService Key |
| STORAGE | 本地 GCM 加密文件为主，按企业向 OSS 或 COS 的 S3 兼容接口备份已关联密文。 | 私有桶、写入权限、生命周期及兼容性验收。未实现云端自动恢复和删除同步 |
| SIGN、CREDIT、INVOICE | 同号提交和查询、签署或授权跳转、冻结金额与期限复核、解冻、已审核发票及合同 PDF 私有归档。 | 需部署下述厂商适配服务。签约模板先绑定本企业 SIGN 账号，开票以财务审核为前置条件 |
| GPS、VIOLATION | 店铺车队权限与车辆所属门店双重核对，查询已绑定设备在线状态或违章条数。 | 需厂商适配服务。不返回轨迹，不自动扣款 |
| MODEL、EXTRA | 车型页和增值服务详情按本地已上架商品读取外部说明，失败保留本地信息。 | 需厂商适配服务。同步说明不改动本地定价和库存 |

平台日额度按供应商合计，UTC 零点自动换日。校验、启用及业务取用会占用额度，单次业务可能调用多项能力。微信支付回调验签不占用外呼额度。此计数按服务取用统计，无法代替厂商账单。尚未实现月预算、主备切换、分级发布、计费用量对账或完整的任务重放后台。

## 签名适配服务契约

下列七项由海域应用调用受控 HTTPS 服务，协议为本阶段定义。它们**还需要部署厂商侧转换与验签实现**，直接填写腾讯电子签或其他厂商原始密钥不能替代适配服务。企业表单填写独立的接入 ID 和高熵签名密钥，签约和信用还需渠道小程序 AppID。部署层配置 haiyu.provider.bridge.sign、credit、invoice、gps、violation、model、extra 各自的固定 HTTPS 路径。业务端无 URL 输入，出站不跟随重定向。

- POST UTF-8 JSON 包含 tenant、account、service、action、request、data。接收方核对 X-Key 所属租户、账号和服务，校验 X-Time 秒级时间戳、X-Nonce 随机数及 X-Signature，拒绝重放。按企业、账号、服务、动作和请求号幂等，重复 SUBMIT 必须查已有单据。凭据轮换应保持同一外部主体和历史单据可查询。
- 请求签名为 HMAC-SHA256 的小写十六进制。待签文本按 LF 连接 request、时间戳、随机数、原始请求体 SHA-256 小写十六进制。响应头 X-Signature 使用同一密钥，按 LF 连接 response、本次请求随机数、原始响应体 SHA-256 小写十六进制。首行 request 或 response 为固定字面量，末尾不附 LF。
- HTTP 200 响应原样带回 tenant、account、service、action 和 request，外加 status。适配端必须先完成厂商验签及查单。PENDING 可返回 pages/ 开头的 path，引导本人到企业配置的渠道小程序。REJECTED 只用于已确认的业务拒绝。SUCCESS 返回可信字段，超时或无效回执不会直接置为成功。小程序无渠道结果写接口。
- 签约、开票、冻结和释放的提交响应只作受理提示，最终状态按[回调协议](PHASE4.md)处理。SIGN 和 INVOICE 的最终回执带 reference、pdf，PDF 为 Base64，发票另带 invoiceCode。CREDIT 返回 reference、score、threshold、limit、untilUtc、authorization、frozenCent，时间用 UTC 本地日期时间字符串，金额为整数分。评估通过但尚未完成冻结时应返回 PENDING。RELEASE 返回解冻流水 reference 和 amountCent。订单发生并发变更时，渠道需对未落账的冻结做补偿与人工核对。
- QUERY 返回的 GPS 数据为 serial 与布尔 online，VIOLATION 为 plate 与非负 count，MODEL 和 EXTRA 为不超过 500 字符的 description。小程序仅展示必要字段。
- 调度任务按芋道租户上下文逐个处理，租约首轮 90 秒，逐次退避至 30 分钟。运维可按租户关联 sys_mini_request 与 sys_provider_dispatch 的 request_no 和 job_key 排查。不要复制原始证件、PDF、请求密文或密钥到日志。

## 离线验收

在项目根目录运行以下命令。后端测试脚本使用独立临时 MySQL，HTTP 检查另起临时 Redis 和回环 Spring 服务。测试使用模拟身份与临时凭据。

```powershell
python haiyu-backend/yudao-module-haiyu-mini/scripts/test_mysql.py
python haiyu-backend/yudao-module-haiyu-mini/scripts/preview.py --check
node --test haiyu-miniprogram/tests/*.test.js
```

生产验收仍需真实渠道沙箱、支付通知及退款、真机手机号与订阅、授权跳转、厂商适配服务、存储恢复演练和阿里规约静态扫描。
