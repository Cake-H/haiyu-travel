# 第二阶段小程序功能与验收清单

> 本页记录第二阶段交付范围。复核、补退、签约、开票与渠道回执的现行约定见[履约与资金回执](PHASE4.md)。

依据《海域出行一站式综合服务平台 产品总体设计与需求说明书 V1.0 (4)》的客户、车队、订单状态、财务、客服与权限规则，以及《功能清单与接口台账 V1.0 (1)》功能编号、页面清单和接口台账。页面沿用黑金 D 方案，按业务状态组合展示，22 个原生页面共用两个底部入口。台账的业务场景与物理页面并非一一对应。

## 部署顺序

1. 已有第一阶段库保留原数据，选定业务库执行 [019_mini_services.sql](sql/019_mini_services.sql)。没有修改根初始化脚本。019 仅补充报价选项与加密渠道申请，两次运行结果一致。新库顺序见 [README](README.md)。
2. 服务端分别配置 `HAIYU_MINI_PRIVACYKEY`、`HAIYU_MINI_DELIVERYKEY`、`HAIYU_MINI_EVIDENCEKEY`，每个使用不同的随机 32 字节密钥，按 Base64 编码。私有目录 `HAIYU_MINI_EVIDENCEDIR` 必须在静态目录外。缺少隐私密钥时无法生成含联系人的报价。临时脚本自动生成一次性密钥。
3. 先验证门店、部门、员工、会员、商品和库存。订单、车辆、服务记录和财务均使用原表。C 端按会员和客户关联授权。B 端由 org_mini_staff、在职状态、芋道订单权限、部门范围和任务归属共同授权。车队另需 fleet 权限，代客开单、客户查询、门店派单另需调度授权。撤权后下次请求重新校验。
4. 首次联调执行 `python haiyu-backend/yudao-module-haiyu-mini/scripts/test_mysql.py`、`python haiyu-backend/yudao-module-haiyu-mini/scripts/preview.py --check`、`node --test haiyu-miniprogram/tests/*.test.js`。要保留临时预览供开发者工具访问，去掉第二条命令中的 `--check`。预览账号和微信配置见 [前端说明](../../haiyu-miniprogram/README.md)。

## 台账逐项对应

表内省略通用前缀 `/app-api/haiyu/mini/`。除静默恢复、营业门店、车型、公开媒体和 Pay 内部通知外均需登录。个人端与店铺共用的接口通过是否传 storeId 选择授权范围。单据号、文件号、门店编号本身不授予访问权。

| 台账 | 页面与接口 | 当前行为及待联调部分 |
| --- | --- | --- |
| 04 | work、work/operators | 实时校验绑定、员工状态、当班时间、部门权限。 |
| 11 | login、session/restore | 复用芋道会员微信手机号登录。仅恢复已绑定会员，退出后清除恢复标记。微信登录待 AppID。 |
| 12 | credentials、provider/rebind | 复用微信新号授权和原会员唯一性校验。保留同一档案的新旧号码密文、尾号和租户 HMAC。号码冲突转人工复核，未跨会员自动迁移资产。 |
| 14、15 | credentials、provider/identity、overview、confirm | 四张证件分面上传，姓名、证件号、有效期及实名匹配通过后由本人确认。报价提交复核准驾车型、有效期和黑名单。OCR 与实名渠道待接。 |
| 16、63 | contract、provider/credit | 评估通过后仍需已核实的冻结授权，额度及期限须覆盖租车押金和租期。未授权按普通押金。当前只支持整笔租车押金授权，违章押金另收。取消、结清后登记待解冻动作。 |
| 18 | customer、care/customer | 调度员按完整手机号查本店档案或历史客户，脱敏显示资质、限制、订单及违章、车损、发票、工单计数。 |
| 21、56 | notices、center/notices、read、queue | 已发送站内信、已读和门店逾期、异常、结算、回访提醒。订阅消息、短信发送、自动催收和风控处置仍需中台对接。 |
| 23、36、37 | home、cars、detail、stores、cars、media | 门店时段与定位排序、可用库存、车型分组排序、日价上限、座位、挡位、图片和导航。定位需微信授权，直线距离仅作提示。 |
| 38 | detail、media | 公开全景长图横向浏览与热点。未提供球面投影、陀螺仪或实车全景素材。 |
| 26、30、31 | work、fleet/register、faults、maintain、restore | 清洁、补油电、车况、耗材、照片、维修阶段、停运时长与锁库恢复。整备和故障支持本页按请求标识重试。 |
| 33、34 | fleet/key、transfer、fleet/apply、pending、process | 扫码领还和押金登记，申请人不能自批。出库前检查库存及钥匙，目标店确认入库，转移可用日库存。 |
| 39–43 | confirm、options、quote、book、customer | 共享 RentalPricing 和 RentalBookingService。日租金、免租、基础费、按日或按单增值服务、配送和押金。联系人加密，开单员工和客户分开留痕。代客订单由顾客本人付款，未启用员工代付。 |
| 45 | orders、order、work/search、file | 按门店当地日期查询今日、本周，按状态、完整车牌、订单号、客户手机号过滤。订单展示费用、进度、资质、导航、凭证和签署状态。 |
| 46–48 | change/preview、submit、history | 试算改期、改址、续租、提前还车和阶梯取消费用，按原订单复核已用券。未发起收款的待支付单即时重锁，保留旧版本。已支付单进入复核或待补退，生效条件见下文。 |
| 49、50 | contract、provider/contract、sign、file | 按店铺车型读取已发布模板，提交复核模板编号、正文摘要和订单版本。服务端接收核验后 PDF 并归档，客户可下载。渠道签署界面与真实验签待接。 |
| 51–54 | work、handover、settlement/summary、calculate、confirm | 任务、扫码、照片和签字确认单、交接凭证预览。按两次稽核结果、里程、油电、超时、结案费用和净实收生成版本化结算。稽核和打回属于运营后台。暂未实现凭证分享、打印。 |
| 55、57、58 | order、aftercare、work/incident、care/violation、violations | 异常登记、按车辆实际租期绑定违章证据、截止时间和扣款查询。责任认定、实际换车调度、保险处理、超期扣缴仍由中台或后台处理。 |
| 59 | aftercare、tickets、care/review、create | 完成订单允许三维评分、标签、图片和一次待审核评价，投诉关联本人订单。 |
| 60、62、64–67 | settlement、payment/submit、notify、refund-notify、settlement/dispute | 租赁、增值服务和押金分账，结算正差额补付，普通租车押金退还申请与原路退款接口、流水和申诉。需后台双审。违章押金按观察期后另行处理。结算负差额和退改按原支付单及明细生成待审批退款单，扣除已退和在途退款余额。日对账和人工核销由后台执行。 |
| 69 | invoice、provider/title、invoice、invoices | 本人加密抬头，按已结清应收申请开票，失败或作废后重开。审核通过后才可交渠道，开具后本人查阅 PDF。 |
| 72、74 | tickets、care/tickets、history、reply、follow | 咨询、投诉、救援、指派、回复、升级和结单。还车后生成回访，登记满意度、NPS 和建议。 |
| 75 | tickets、help/ask | 优先匹配已发布问答。提供 MiniKnowledgeApi 适配端口，无匹配或服务不可用时可转人工。未连接模型或后台私有知识库。 |
| 82、83、85 | benefits、center/campaigns、coupons | 按门店和时段展示活动。复用芋道 promotion 领券、已用、未用、过期和下单抵扣。新人自动发券和活动发布由营销后台处理。 |

## 业务配置与接口边界

以下为第二阶段交付时的状态。第三方配置、任务执行与联调范围已更新至[第三阶段说明](PHASE3.md)。

- 门店配置沿用 sys_config，店铺值优先，store_id 为 0 时作为企业默认值。下列键名及结构是本次新增的实现约定。部署前需由业务方确认金额和时段。未对正式库写入费率。
- `order.return_rates` 的 hourly、cap、energy、includedKm、excessKm 分别表示每超时一小时费用、超时费用上限、每少一个油电百分点费用、包含公里数与每超一公里费用。金额单位均为人民币分。超时向上取整，超公里费用四舍五入到分。无配置时拒绝生成结算。发生费用的门店须完整填写五项。
- `order.cancel_tiers` 是由 hours 和 basisPoints 组成的数组，匹配距取车剩余整小时不超过当前时长的最大档，万分比取 0 至 10000。需要含 0 小时档。提前还车当前按新租期重算，独立退费比例规则仍待业务确认。
- `customer.published_faq` 是由 terms 字符串数组和 text 答案组成的数组。只放可对客展示的文本。当前工单救援时限 15 分钟、其他工单 24 小时、还车后一天安排回访，均为联调默认值。时间字段在数据库按 UTC 保存。门店筛选按门店时区，调拨和违章录入按设备当地时间换算。
- 公开车型文件只读取同租户、在架车型、security_level 为 1 的有效图片，object_key 须带租户前缀。全景热点 hotspot_config 使用 x、y 百分比和 label、description。营销活动 rule_config 读取 image 和 description，仅展示明确关联当前门店的发布记录。
- 支付应用订单、退款内部通知分别使用 `payment/notify` 和 `payment/refund-notify`。对外渠道回调先由原 Pay 验签。后台双审完成后调用 MiniRefundService.submitApproved，回执重新查询 Pay 核对订单、渠道和金额。新增交易默认关闭。未接财务审批调用前不会自动退款。
- 已付款变更由后台完成审核、差额收退和补充协议后调用 MiniChangeService.effective。收退款引用 fin_payment.change_id 和 fin_refund.change_id，签署的补充协议在 sys_file_link 绑定 RENT_CHANGE 和 SIGNED。生效时复核资金与库存，原合同和价格版本保留。解约要求完成退款、退押及合同撤销。仍需接通后台审批触发、变更正差额收银和异常补偿。小程序不能自行批准。
- 第三方适配器必须在认证的租户上下文内调用 MiniProviderService。按 request_no 幂等领取 claim，关联启用的 sys_provider_account 和 sys_provider_grant。OCR 调用 document 读取私有图片，可信回执调用 verifiedDocuments。信用渠道按 verifiedCredit、authorized、released 分别写入评估、冻结、解冻。SIGN 与 INVOICE 调用 archived 存入已核实的 PDF。以上均为进程内接口，客户端无渠道结果写权限。渠道 SDK、真实回调验签、重试调度、日额度控制和生产对象存储仍待接入。
- 现有数据升级后，旧报价缺少新选择快照时需要重试算。旧订单没有 rent_order_revision 时不能直接改期，需按原快照核对迁移。证件上传使用私有目录暂存，不得将其暴露为静态地址。需在投产前配置密钥托管、轮换、附件清理、隐私授权和正式协议。

## 验收范围

- 隔离数据库重放 018 和 019。测试覆盖并发锁车、跨账号和跨门店权限、代客开单、日计增值服务、改期版本、重复回执、签署摘要、PDF 与交接凭证读取、整备、停运、钥匙、调拨、结算重算和补收、退押双审、信用冻结与解除、工单、评价、回访和开票申请。
- HTTP 验证使用临时芋道全量库和 Redis、真实应用登录和租户权限。JUnit 中的会员、支付、签署和证件渠道用测试替身或测试回执。测试 PDF 只验证加密存取，不代表电子签有效性。
- 微信编译器检查 WXML、WXSS。Node 检查页面注册、事件处理、权限变化、金额转换、旧会话响应和代客报价。真机、审批后台联动、真实第三方渠道和完整阿里 Java 规约静态扫描尚未验收。
