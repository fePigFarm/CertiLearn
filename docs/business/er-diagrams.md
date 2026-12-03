# ER 图

> 文档目的：以图形方式描述 CertiLearn 核心业务对象之间的关系。
> 适用范围：产品、开发。
> 最后更新：2026-12-03

## 1. 核心业务 ER 图

```mermaid
erDiagram
    EXAM_PROJECT ||--o{ EXAM_SUBJECT : "包含"
    EXAM_SUBJECT }o--o{ COURSE : "对应"
    COURSE ||--o{ CHAPTER : "包含"
    CHAPTER ||--o{ LESSON : "包含"
    COURSE }o--o{ PRODUCT : "被打包为"
    USER ||--o{ CART_ITEM : "拥有"
    PRODUCT ||--o{ CART_ITEM : "被加入"
    USER ||--o{ ORDER : "下单"
    ORDER ||--o{ ORDER_ITEM : "包含"
    PRODUCT ||--o{ ORDER_ITEM : "被购买"
    ORDER ||--o{ PAYMENT : "发起"
    PAYMENT ||--o{ ENTITLEMENT : "发放"
    USER ||--o{ ENTITLEMENT : "拥有"
    COURSE ||--o{ ENTITLEMENT : "被授权"
    ENTITLEMENT ||--o{ LEARNING_RECORD : "产生"
    LESSON ||--o{ LEARNING_RECORD : "被学习"
```

## 2. 后台权限 ER 图

```mermaid
erDiagram
    ADMIN_USER ||--o{ ADMIN_USER_ROLE : "拥有"
    ROLE ||--o{ ADMIN_USER_ROLE : "被授予"
    ROLE ||--o{ ROLE_PERMISSION : "包含"
    PERMISSION ||--o{ ROLE_PERMISSION : "被分配"
```

## 3. 说明

- 上图仅为业务关系示意，字段级别设计见 [../database/table-design.md](../database/table-design.md)。
- 课程与考试科目为多对多关系，需通过中间表关联，具体是否成立待业务确认。
- 权益发放时机、退款回收策略待补充，会影响 `ENTITLEMENT` 与 `ORDER` 的关系设计。

## 4. 变更记录

| 日期 | 变更内容 | 变更人 |
| --- | --- | --- |
| 2026-12-03 | 建立 ER 图骨架 | - |
