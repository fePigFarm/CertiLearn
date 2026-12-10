# 技术文档

本目录存放 CertiLearn 全项目共用的技术文档。文档与代码一起纳入 Git 版本管理，
业务规则变化、数据库调整都可以通过 `git log` / `git diff` 追溯。

## 文档地图

| 分类 | 目录 | 文档 |
| --- | --- | --- |
| 需求 | `requirements/` | [产品需求](requirements/product-requirements.md) |
| 业务 | `business/` | [业务总览](business/business-overview.md) · [业务对象](business/business-objects.md) · [ER 图](business/er-diagrams.md) |
| 数据库 | `database/` | [数据库设计](database/database-design.md) · [表结构设计](database/table-design.md) · [表命名规范](database/table-naming.md) · `sql/` |
| 接口 | `api/` | [接口设计](api/api-design.md) |
| 架构 | `architecture/` | [系统架构](architecture/system-architecture.md) · [技术选型](architecture/technology-stack.md) |
| 部署 | `deployment/` | [部署架构](deployment/deployment-architecture.md) · [环境配置](deployment/environment-configuration.md) |

学习笔记：[ExamProjectYear 相比 ExamProject 新增的知识点](learning/exam-project-year.md)。

## 文档边界

| 内容 | 归属 |
| --- | --- |
| 业务对象、业务规则、ER 图 | `business/` |
| 数据表、字段、索引、DDL | `database/`（DDL 放 `database/sql/`） |
| 接口路径、参数、响应 | `api/` |
| 模块划分、技术选型、分层约定 | `architecture/` |
| 部署拓扑、环境变量、发布流程 | `deployment/` |

## 写作约定

1. 每篇文档开头包含：文档目的、适用范围、最后更新时间。
2. 超过三个章节的文档添加目录（TOC）。
3. 文末保留「变更记录」表，记录日期、变更内容、变更人。
4. 术语首次出现时给出中英文对照，与 `business/business-objects.md` 保持一致。
5. DDL 变更以新文件追加（如 `sql/2026xxxx_xxx.sql`），不要直接改历史上线过的脚本。
6. 尚未确定的内容统一标注「待补充」或「待确认」，不要编造业务规则。
