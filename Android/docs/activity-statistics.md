# 活跃统计

统计由 MeQR 自有同步服务提供。App 默认在启动、回到前台及关闭同步设置时尝试上报，不另设统计授权弹窗、开关或停止入口。上报失败不阻塞使用，不触发完整卡片同步。

## 口径

| 指标 | 统计单位 | 去重方式 |
| --- | --- | --- |
| `sync_profiles` | 活跃同步卡片 | 同一个云端 profileId 每天、自然月各计一次，多设备共用 |
| `local_installations` | 未同步安装的近似活跃数 | 本机成功回执缓存，无服务器身份标识 |

服务按北京时间划分自然日与自然月，不补报离线旧日。同步卡片不是统一账号：一个人的多张卡片分别计数。未同步统计在重装、清除数据、丢失响应重试、多设备及切换同步状态时可能重复。这两个指标分开展示，不能称为去重人数，也不能从每日汇总相加得出月活。

## 请求和回执

- 同步卡片：`POST /sync-v1/profiles/{profileId}/activity`，Body `{}`，复用现有同步 Bearer 凭证。客户端只缓存服务器确认的日期。服务器在同一 SQLite 写事务中鉴权、插入每日记录、更新日汇总，并根据本月是否已有记录更新月汇总；并发和丢失响应重试不会重复计数。
- 未同步：先 `GET /sync-v1/activity-period`，再 `POST /sync-v1/activity`，Body 仅包含 `day`、`countDay`、`countMonth`。不带 Authorization 或安装、设备标识。服务器日期变化返回 409，下次回前台重试。
- 客户端仅在完整成功回执到达后缓存日期／月份。请求成功但响应丢失时，未同步请求可能重复；仅依靠本地 Boolean 无法消除这个误差。
- 凭证读取失败或同步凭证失效时跳过相应统计，不降为未同步安装计数。

统计请求没有卡片、Tag、二维码或图片内容。服务不改同步文档和 revision。日／月汇总不公开提供查询接口。

## 运维与保留

服务文件为 `/opt/meqr-profile-sync/activity_service.py` 和 `sync_http.py`。数据库复用 `/var/lib/meqr-profile-sync/sync.sqlite3`，新增 `activity_days`、`activity_totals` 及日期索引。同步卡片每日明细保留最近 62 个自然日，启动、请求及每小时清理；汇总长期保留。删除云端卡片级联删除其明细，不回减已有汇总。备份另受现行政策说明约束。

通过 SSH 在服务器只读查看汇总：

```sh
sudo -n python3 /opt/meqr-profile-sync/activity_service.py \
  /var/lib/meqr-profile-sync/sync.sqlite3 --day 2026-10-20
```

输出分别包含两种口径的 `day` 和 `month`。功能从支持统计的新版 App 上报后累计，无法恢复此前日活或月活。

Admin 总览看板现有登录接口 `/api/overview` 包含 `activity` 汇总，每 5 秒刷新四项日／月指标，并标注北京时间及近似口径。Admin 后端从同步进程仅绑定 `127.0.0.1:8792` 的 `/activity-summary` 读取汇总，不开放数据库权限或任何公网代理路径。统计失败显示暂不可用，不以零掩盖故障。

## 隐私与发布

中英文政策包含使用统计补充说明。不加入第三方 SDK，不用于广告或跨应用追踪，不增加 ATT 请求。iOS 隐私 manifest 声明用于 Analytics 的 User ID 和 Product Interaction：同步卡片编号使部分统计可与现有资料关联，因此不宣称全部匿名。

App Store Connect 发布前需同步审核 App Privacy 中的 User ID、Product Interaction、Analytics 和关联情况；Android 商店的数据安全表也应与实际处理一致。代码中的 manifest 不会自动替代商店表单，本次未提交这些表单或发布商店版本。

删除请求联系 meqrsupport@icloud.com。可定位的同步明细可处理删除；匿名汇总无法定位单次上报。

## 验证

服务端 `python3 -m unittest test_activity test_sync_service test_sync_http -v` 覆盖并发去重、跨日／月、鉴权、事务回滚、保留期、删除与 HTTP 行为。iOS `Tests/test_activity_reporting.py` 验证真实 reporter 的默认上报、缓存、回执及重入；Android `ActivityInstrumentation` 在以 `.activitycheck` 结尾的独立包验证 reporter 及首次打开没有统计授权弹窗，使用模拟传输和预置当日成功缓存，不向生产写计数。
