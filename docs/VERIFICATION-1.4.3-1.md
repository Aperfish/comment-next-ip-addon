# 1.4.3-1 构建验证

日期：2026-12-07（Asia/Taipei）

- 构建输入：原作者的评论 Next 1.0.13 官方 JAR，沿用高精度 IPv4/IPv6 数据库及隔离定位客户端。
- 1.0.13 SHA-256：53206d2eaeeebe05e4be531ccbf8ec31235850fca81732cc990fc8140f0a32cc
- 新版验证输入：评论 Next 1.4.3 官方 JAR，SHA-256：e477e2a1cc8a6b35337ab707fd37a77f5d161407a1fd4676e5d39dc436d192e7
- 输出：dist/comment-next-ip-addon-1.4.3-1.jar
- SHA-256：bcfd875abd43a3331f80f72a23ae246ba9da08a4d4bc7c03bb8c0ba5bb071cdd

通过：72 项区县断言、19 项原格式回归、并发与缓存、访客地址和响应、依赖注入、旧版链接、27 项持久化回归。使用真实 1.4.3 JAR、Halo 2.27.1 API、Spring WebFlux、Reactor 及对应网络组件额外执行 StoredLocationTest modern 34 项断言，通过原生 annotation 多段地名读取、三个 ControllerBuilder 注册、原版属地开关、实际内置数据库回退的测试。

实机验证：已在 Halo 2.27.1 / 评论 Next 1.4.3 环境安装启用，执行历史评论与回复重建，并验证公开评论 API 返回增强后的多段属地、访客位置接口返回成功。部分在线查询失败记录保留已有属地，符合容错设计。发布 JAR 的 SHA-256 与现场已安装制品一致。

尚未进行主动发布新评论的实机验收；上述验证也不代表全部前置版本或定位服务兼容。
