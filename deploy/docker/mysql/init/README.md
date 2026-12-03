# MySQL 初始化脚本目录

将需要在容器**首次创建**时执行的 SQL 脚本放在这里，文件名按执行顺序排序（如
`01-schema.sql`、`02-init-data.sql`）。

说明：

- 仅在数据卷为空、MySQL 首次初始化时执行，后续重启不会重复执行。
- 正式的业务 DDL 应放在 `docs/database/sql/` 下做版本管理，这里只放本地/测试需要的最小初始化脚本。
- 如需重置：`docker compose down -v` 后重新 `up`。
