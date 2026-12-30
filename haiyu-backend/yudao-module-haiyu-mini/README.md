# 海域出行小程序后端

## 工程边界

采用《海域出行 Web 后台与业务中台开发方案》规定的芋道 JDK 17 单体基线。小程序后端位于统一后端工程的 `yudao-module-haiyu-mini` 模块，继承 `../pom.xml`，由 `yudao-server` 统一装配和启动。微信小程序前端位于项目根目录的 `haiyu-miniprogram`。

| 依据 | 落地位置和规则 |
| --- | --- |
| 总体方案 §2.5、§4.2、§4.3，用户本次指令 | 原生微信单小程序。会员和店铺共用会员登录，店铺接口按会员绑定、操作权限、门店和任务实时鉴权。Web 管理员令牌不用于小程序。 |
| 中台方案「芋道复用与模块架构」，台账 11、36–41、45 | 复用 Member、System、商品 SPU、优惠券、Pay、Spring Security、租户上下文、限流和统一响应。台账 03 为对外开放接口，内部端点使用 `/app-api`。 |
| 总体方案 §3.5、§5.2 和订单规则 | 原 `yudao-module-haiyu` 中的 RentalPricing、RentalBookingService、RentalExpiry 抽出共享落单逻辑，区分会员和门店来源，共用按日库存和超时释放。 |
| 台账 4、51–55、60、62 | 主管核对在岗和部门范围后派单。支付确认、合同归档、任务、核销、车辆状态与交接凭证分别入原库的交易表和流水。 |
| 根目录《阿里巴巴 Java 开发规范手册》 | 参照命名、分层、异常、参数化 SQL、唯一索引、事务回滚和单测章节。新表使用 id、gmt_create、gmt_modified，金额用整数分。尚未做全项目静态规约认证。 |

`controller/app/mini` 放请求 DTO 与 HTTP 接口，`service/rental` 放授权、查车、预订、支付和交接。SQL 沿用海域租赁模块的 JdbcTemplate 和显式租户参数。共享包内方法沿用芋道同进程事务。第三阶段扩展企业 Web 后台，见[第三方接入说明](PHASE3.md)。

## 数据库

1. 已有库完成海域 016 后依次执行 [018_mini.sql](sql/018_mini.sql)、[019_mini_services.sql](sql/019_mini_services.sql) 和 [020_integrations.sql](sql/020_integrations.sql)。再执行 [021_receipt.sql](sql/021_receipt.sql) 和 [022_review_menu.sql](sql/022_review_menu.sql)。请先阅读[回执、复核和升级检查](PHASE4.md)。选定目标业务库后执行，脚本不切换库、不删表、不授予任何员工权限。新库遵循根目录 `haiyu_travel_init.sql` 文件头，先导入芋道 MySQL、Quartz 和 001，再导入根脚本及 002–016。008、010、017 仅供已有专属企业套餐按需开通。
2. 原表 `cust_customer.member_user_id` 和 `rent_rental_order.quote_id` 依赖 015。新增 `org_mini_staff` 维护一对一会员与员工绑定，`rent_mini_reservation` 保存报价归属、配送密文和预订须知版本。回退时恢复原后端包并保留新增表及流水。存在未结订单时需先处理在途交易。
3. 在企业后台配置员工角色的 `haiyu:operations:order`、部门数据范围和营业门店。查车另需 `haiyu:operations:fleet`。由企业管理员审核后参考 [绑定示例](sql/bind_staff.example.sql) 关联同租户账号。店长调度需显式启用 `is_dispatcher`。普通员工仅查看本人任务及关联订单。派单候选需在 `org_staff_shift` 当班，未排班时主管仍可自行接单。
4. 实际可租车型须在本店有上架车型、SPU、可租车辆、完整价格日历和日库存。报价保留 10 分钟，支付时限 30 分钟。复用原 RentalExpiry 每分钟补偿释放，延时消息仍待接入。营业时段存在配置时按门店时区校验。配送采用同坐标系球面距离、优先级降序、下限含上限不含，仅支持无多边形的距离档。配送费按优惠后租赁款匹配免收门槛。首期到店归还。
5. 证件有效期须覆盖租期。当前只支持相同准驾编码和 C1 覆盖 C2。黑名单不显示风控原因。联系人取当前已绑定手机号的会员本人。预订须知为联调文本，正式协议及版本需业务确认。

## 运行与配置

在项目根目录执行。JDK 取自 JAVA_HOME。已有 Maven 缓存可加 `-o`。

```powershell
mvn -f haiyu-backend/pom.xml -pl :yudao-server -am -DskipTests package
python haiyu-backend/yudao-module-haiyu-mini/scripts/preview.py
```

隔离预览说明及测试账号见 [前端说明](../../haiyu-miniprogram/README.md)。本地开发库保持原启动方式，先应用 018 至 022，配置隐私密钥。正式联调时在现有 profile 列表末尾加 `haiyu-mini`，例如以下命令使用开发库。小程序未注册时无需此 profile。

```powershell
& "$env:JAVA_HOME/bin/java.exe" -jar haiyu-backend/yudao-server/target/yudao-server.jar --spring.profiles.active=local,haiyu-mini
```

| 服务端配置 | 含义 |
| --- | --- |
| HAIYU_PROVIDER_KEY_FILE、HAIYU_PROVIDER_NOTIFY_BASE | [部署配置](src/main/resources/application-haiyu-mini.yaml) 指向凭据主密钥文件和内部 HTTPS 通知服务。会员小程序的 AppID 与 AppSecret 由企业在第三方接入页面录入。 |
| haiyu.mini.privacy-key | 预订、证件和发票必需。单独的 32 字节随机密钥，Base64 编码。环境变量 HAIYU_MINI_PRIVACYKEY。不要与配送或照片密钥共用。 |
| haiyu.mini.public-media-base | 可选。以斜杠结尾的 HTTPS 公共媒体根地址，仅服务公开的车型素材。 |
| haiyu.mini.delivery-key | 独立随机 32 字节密钥的 Base64 值。AES-GCM 绑定租户和报价。未配置时不能提交送车报价。 |
| haiyu.mini.evidence-dir、haiyu.mini.evidence-key | 静态站点之外的私有绝对目录及另一把 32 字节 Base64 密钥。本机加密存储为主，可按企业开启对象存储密文备份。生产环境需另行落实备份验证、主密钥轮换和过期清理。 |
| yudao.pay.transactions-enabled | 默认关闭，沿用 HAIYU_PAY_TRANSACTIONS_ENABLED。真实交易需企业商户、微信 V3 证书及密钥、核对 AppID，配置 HAIYU_PAY_CALLBACK_BASE_URL 和微信通知公网 HTTPS 路由。 |

真实收款还需启用 `haiyu-rental` 支付应用及 `wx_lite` V3 渠道。平台授权 `sys_provider_grant.provider_code=WECHAT`，本租户 `sys_provider_account` 使用 PAY、WECHAT、haiyu-rental 和对应商户号 external_account_ref。第三方接入页面在启用时自动绑定商户号和支付渠道。支付应用的订单通知地址指向内部 `/app-api/haiyu/mini/payment/notify`。网关只让 Pay 通知任务访问此地址。微信渠道回调由原 `/admin-api/pay/notify/order` 处理。通知再次向 Pay 查询并核对支付单号、金额和渠道。未确认关单时保留库存。不要仅凭前端回调修改订单。

## 接口与验收

以下相对路径统一位于 `/app-api/haiyu/mini`。使用 `tenant-id`、`terminal=10`、会员 Bearer 令牌。身份接口沿用 `/app-api/member/auth/login`、`weixin-mini-app-login`、`logout`。金额字段均为分，客户端传门店本地 ISO 日期时间，租赁时刻入库为 UTC。

| 场景 | 接口 | 状态与保护 |
| --- | --- | --- |
| 游客 | GET stores、cars | 已做 HTTP 测试。门店和租期过滤、售罄标记、日均租金与押金 |
| 会员 | GET me、coupons | 已做 HTTP 测试。无授权时 branches 为空，个人页隐藏入口 |
| 预订 | POST quote、book、cancel，GET orders、order | 报价锁、会员归属、准驾复核、优惠、费用快照及日库存。自助取消仅限未发起收款的待支付订单 |
| 支付 | POST payment/submit、payment/notify | 服务端获取 openid 和核算金额。已用 Pay 测试替身验证分账、错额拒绝及重复通知。真实签名、支付、超时关单与异常对账待商户联调 |
| 门店 | GET work/orders、work/order、work/vehicles、work/tasks、work/operators | 按功能权限、部门和任务分配过滤。已验证跨账号、跨门店和撤销绑定 |
| 作业 | POST work/assign、work/accept、work/incident | 派单与接单同事务写流水，异常登记包含换车、逾期、车损和事故等类别 |
| 交接 | POST code、work/photo、work/handover | 短期单次码存摘要。按顺序拍左前、右前、左后、右后、仪表和客户签字确认单，每张 JPEG 不超过 4 MB。仅已接单员工可上传核销。还车后进入待还车阶段并生成整备任务 |

### 可重复验证

```powershell
python haiyu-backend/yudao-module-haiyu-mini/scripts/test_mysql.py
python haiyu-backend/yudao-module-haiyu-mini/scripts/preview.py --check
node --test haiyu-miniprogram/tests/*.test.js
```

第一条使用临时 MySQL 8，重跑 018 至 021，离线执行 Maven 定向测试并打包。并发预订由两个不同会员竞争同一车辆。会员、角色、Pay 用替身，签章与 PDF 使用临时测试回执。第二条另建临时 MySQL、Redis，运行打包后的 Spring Boot 和真实会员登录 HTTP 流程，随后退出。第三条执行小程序逻辑测试。未在生产库执行脚本，未验证真实微信授权、支付、签署和真机相机。

### 第二阶段

见 [功能台账、接口与联调边界](PHASE2.md)。其中列出变更生效、资金复核、合同归档、信用授权和知识库对接条件。
