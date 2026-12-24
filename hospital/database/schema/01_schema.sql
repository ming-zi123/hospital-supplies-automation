-- 先创建 hospital_qa 和 19 张业务表，显式使用 InnoDB。
-- 部分来源表后建，因此 stock_movement 的外键在脚本后段补上。
-- =============================================================
-- 医院耗材院内供应链管理系统 · 表结构
-- 目标库：hospital_qa     MySQL 8.4 / InnoDB / utf8mb4
-- 对应报告：模板 表 3（关系模式与键）、表 5（数据字典）、表 6（约束及保障位置）
-- 说明：所有跨表业务校验（累计发放量、累计退回量、方向匹配）
--       由服务层在事务内加锁校验，DDL 只放能静态表达的约束。
-- =============================================================

CREATE DATABASE hospital_qa
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_0900_ai_ci;
USE hospital_qa;

-- -------------------------------------------------------------
-- 一、基础档案（5 张）
-- -------------------------------------------------------------

-- 一行描述一种分类，代码唯一。把分类名抽出，避免每个耗材重复保存同一组分类属性。
-- 目录用 category_id 归类。修改类名只影响显示，不重写入库批次或流水。
CREATE TABLE item_category (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    category_code VARCHAR(32)  NOT NULL                COMMENT '分类编码',
    category_name VARCHAR(100) NOT NULL                COMMENT '分类名称',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_code (category_code)
) ENGINE = InnoDB COMMENT = '耗材分类';

-- 一个编码描述一种规格与最小发放单位。目录用于选品，采购到货价留在批次，数量留在仓库余额。
-- 请领阶段只需品种，发放时才选批。停用保留历史。目录名称和厂家仍可修改，
-- 因此历史展示的当前名称不等于冻结的名称快照。
CREATE TABLE item (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    category_id  BIGINT       NOT NULL                COMMENT '所属分类',
    item_code    VARCHAR(32)  NOT NULL                COMMENT '耗材编码，唯一',
    item_name    VARCHAR(100) NOT NULL                COMMENT '耗材名称',
    spec         VARCHAR(100) NULL                    COMMENT '规格',
    unit         VARCHAR(16)  NOT NULL                COMMENT '最小发放单位',
    manufacturer VARCHAR(100) NULL                    COMMENT '生产厂家',
    status       VARCHAR(16)  NOT NULL DEFAULT 'ENABLED' COMMENT '启停状态',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_item_code (item_code),
    KEY idx_item_category (category_id),
    KEY idx_item_name (item_name),
    CONSTRAINT fk_item_category FOREIGN KEY (category_id) REFERENCES item_category (id),
    CONSTRAINT ck_item_status CHECK (status IN ('ENABLED', 'DISABLED'))
) ENGINE = InnoDB COMMENT = '耗材目录';

-- 一行代表一个领用科室。科室编码用于业务识别，内部 id 用于关联用户、二级库、请领单。
-- 若每张单都存科室名称，更名时容易出现多种写法。
-- 同一科室可有多个账号、多个请领单，最多一座二级库。系统按仓库归属推导消耗科室。
CREATE TABLE department (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    dept_code  VARCHAR(32)  NOT NULL                COMMENT '科室编码',
    dept_name  VARCHAR(100) NOT NULL                COMMENT '科室名称',
    status     VARCHAR(16)  NOT NULL DEFAULT 'ENABLED' COMMENT '启停状态',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dept_code (dept_code),
    CONSTRAINT ck_dept_status CHECK (status IN ('ENABLED', 'DISABLED'))
) ENGINE = InnoDB COMMENT = '科室';

-- 用一张表同时描述中心库和科室二级库，使入库、调拨、库存、消耗都引用同一种仓库主键。
-- CENTRAL 不绑定科室，SUB 必须绑定。department_id 唯一保证一科至多一库。
-- 函数唯一索引把中心库映射到 1，其他库映射为空，仍需初始化建好中心库。
CREATE TABLE warehouse (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    warehouse_code VARCHAR(32)  NOT NULL                COMMENT '仓库编码',
    warehouse_name VARCHAR(100) NOT NULL                COMMENT '仓库名称',
    warehouse_type VARCHAR(16)  NOT NULL                COMMENT 'CENTRAL 中心库 / SUB 二级库',
    department_id  BIGINT       NULL                    COMMENT '归属科室，中心库留空',
    status         VARCHAR(16)  NOT NULL DEFAULT 'ENABLED' COMMENT '启停状态',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_warehouse_code (warehouse_code),
    UNIQUE KEY uk_warehouse_dept (department_id),  -- MySQL 唯一索引允许多个 NULL，中心库留空，另设唯一约束
    CONSTRAINT fk_warehouse_dept FOREIGN KEY (department_id) REFERENCES department (id),
    CONSTRAINT ck_warehouse_type CHECK (warehouse_type IN ('CENTRAL', 'SUB')),
    CONSTRAINT ck_warehouse_status CHECK (status IN ('ENABLED', 'DISABLED')),
    CONSTRAINT ck_warehouse_dept CHECK (
        (warehouse_type = 'CENTRAL' AND department_id IS NULL)
        OR (warehouse_type = 'SUB' AND department_id IS NOT NULL)
    )
) ENGINE = InnoDB COMMENT = '仓库：中心库 + 每科室一个二级库';

-- 一行代表一个应用身份，登录名唯一。
-- 角色约束允许 ADMIN、CENTRAL、DEPT、FINANCE。只有 DEPT 绑定科室。
-- 业务单据通过不同外键区分创建人、审核人、过账人和作废人。应用会话身份与连接数据库的共享账号分开。
CREATE TABLE app_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    login_name    VARCHAR(64)  NOT NULL                COMMENT '登录名',
    password_hash CHAR(64)     NOT NULL                COMMENT '口令摘要 SHA-256（原型，生产应换 BCrypt）',
    display_name  VARCHAR(100) NOT NULL                COMMENT '显示名称',
    role          VARCHAR(16)  NOT NULL                COMMENT 'ADMIN/DEPT/CENTRAL/FINANCE',
    department_id BIGINT       NULL                    COMMENT '科室角色必填',
    status        VARCHAR(16)  NOT NULL DEFAULT 'ENABLED' COMMENT '启停状态',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_login (login_name),
    KEY idx_user_dept (department_id),
    CONSTRAINT fk_user_dept FOREIGN KEY (department_id) REFERENCES department (id),
    CONSTRAINT ck_user_role CHECK (role IN ('ADMIN', 'DEPT', 'CENTRAL', 'FINANCE')),
    CONSTRAINT ck_user_status CHECK (status IN ('ENABLED', 'DISABLED')),
    CONSTRAINT ck_user_dept CHECK (
        (role = 'DEPT' AND department_id IS NOT NULL)
        OR (role <> 'DEPT' AND department_id IS NULL)
    )
) ENGINE = InnoDB COMMENT = '用户';

-- -------------------------------------------------------------
-- 二、库存（4 张）
-- -------------------------------------------------------------

-- 一张到货凭证一行，记录收货库、供货单据和经办信息。内部 RK 编号唯一，
-- 供货方编号与系统主键分开。
-- PENDING 可已有批次但未入实物账。POSTED 后按批次分别记正流水，
-- 单头只记录一次过账行为。
CREATE TABLE receipt (
    id               BIGINT      NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    receipt_no       VARCHAR(32) NOT NULL                COMMENT '入库单号',
    warehouse_id     BIGINT      NOT NULL                COMMENT '中心库',
    supplier_doc_no  VARCHAR(64) NULL                    COMMENT '供货单号',
    status           VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/POSTED',
    created_by       BIGINT      NOT NULL                COMMENT '创建人',
    posted_by        BIGINT      NULL                    COMMENT '过账人',
    posted_at        DATETIME    NULL                    COMMENT '过账时间',
    created_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_receipt_no (receipt_no),
    KEY idx_receipt_wh_status (warehouse_id, status, created_at),
    CONSTRAINT fk_receipt_wh FOREIGN KEY (warehouse_id) REFERENCES warehouse (id),
    CONSTRAINT fk_receipt_created FOREIGN KEY (created_by) REFERENCES app_user (id),
    CONSTRAINT fk_receipt_posted FOREIGN KEY (posted_by) REFERENCES app_user (id),
    CONSTRAINT ck_receipt_status CHECK (status IN ('PENDING', 'POSTED')),
    CONSTRAINT ck_receipt_posted CHECK (
        (status = 'PENDING' AND posted_by IS NULL AND posted_at IS NULL)
        OR (status = 'POSTED' AND posted_by IS NOT NULL AND posted_at IS NOT NULL)
    )
) ENGINE = InnoDB COMMENT = '入库单';

-- 一行表示某次到货中的一种品种、厂家批号与效期组合，数量和单价由该次到货确定。
-- 复购同厂家批号时仍可分开计价。
-- 业务使用内部 lot_id，原入库量不会因发放递减。余额表示各处剩余量。
-- 通过 receipt_id 可以追到外部供货凭证。
CREATE TABLE stock_lot (
    id                  BIGINT        NOT NULL AUTO_INCREMENT COMMENT '内部批次号',
    receipt_id          BIGINT        NOT NULL                COMMENT '来源入库单',
    item_id             BIGINT        NOT NULL                COMMENT '耗材',
    manufacturer_lot_no VARCHAR(64)   NOT NULL                COMMENT '厂家批号，可重复',
    expiry_date         DATE          NOT NULL                COMMENT '有效期，当天有效',
    received_qty        INT           NOT NULL                COMMENT '入库量',
    agreed_unit_price   DECIMAL(12,4) NOT NULL                COMMENT '约定结算单价',
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_lot_in_receipt (receipt_id, item_id, manufacturer_lot_no, expiry_date),
    KEY idx_lot_item_expiry (item_id, expiry_date),
    CONSTRAINT fk_lot_receipt FOREIGN KEY (receipt_id) REFERENCES receipt (id),
    CONSTRAINT fk_lot_item FOREIGN KEY (item_id) REFERENCES item (id),
    CONSTRAINT ck_lot_qty CHECK (received_qty > 0),
    CONSTRAINT ck_lot_price CHECK (agreed_unit_price >= 0)
) ENGINE = InnoDB COMMENT = '入库批次，id 即内部批次号';

-- 每个仓库与内部批次的组合只有一个当前数量。二者是多对多关系，联合主键还能精确定位需要加锁的一行。
-- 查询现存量无需每次重算流水。写入增加了维护责任，必须和流水同事务提交。零余额行可以保留，
-- 缺行与零行在核对时要分开。
CREATE TABLE stock_balance (
    warehouse_id BIGINT   NOT NULL COMMENT '仓库',
    lot_id       BIGINT   NOT NULL COMMENT '内部批次',
    on_hand_qty  INT      NOT NULL DEFAULT 0 COMMENT '现存量',
    updated_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (warehouse_id, lot_id),
    CONSTRAINT fk_bal_wh FOREIGN KEY (warehouse_id) REFERENCES warehouse (id),
    CONSTRAINT fk_bal_lot FOREIGN KEY (lot_id) REFERENCES stock_lot (id),
    CONSTRAINT ck_bal_qty CHECK (on_hand_qty >= 0)
) ENGINE = InnoDB COMMENT = '批次库存，流水之和的物化汇总';

-- 每行是一个库、一个批次的一次有符号增减。调拨有两行，入库或消耗各有一行。作废时再追加反向记录。
-- 来源三选一。业务类型决定正负号，来源与类型联合唯一避免同一动作重复记账。
-- 数据库不能仅用行级 CHECK 保证两端配对，另用 q03 复核。
CREATE TABLE stock_movement (
    id                  BIGINT      NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    warehouse_id        BIGINT      NOT NULL                COMMENT '仓库',
    lot_id              BIGINT      NOT NULL                COMMENT '内部批次',
    movement_type       VARCHAR(24) NOT NULL                COMMENT '变动类型',
    delta_qty           INT         NOT NULL                COMMENT '带符号增减量，调出为负',
    posted_at           DATETIME    NOT NULL                COMMENT '过账时间',
    operator_id         BIGINT      NOT NULL                COMMENT '操作人',
    receipt_lot_id      BIGINT      NULL                    COMMENT '来源：入库批次',
    transfer_line_id    BIGINT      NULL                    COMMENT '来源：调拨明细',
    consumption_line_id BIGINT      NULL                    COMMENT '来源：消耗明细',
    PRIMARY KEY (id),
    KEY idx_mv_wh_lot (warehouse_id, lot_id, posted_at, id),
    -- 每个来源凭证（入库批次 / 调拨明细 / 消耗明细）对每种流水类型最多一行。
    -- 不再把 warehouse_id 放进唯一键：同一来源即使换仓库写第二条同类流水也会被拒绝，
    -- 仓库、批次、方向与数量是否正确由 q03（调拨）和 q11（入库、消耗、非 POSTED 调拨）勾稽。
    UNIQUE KEY uk_mv_receipt (receipt_lot_id, movement_type),
    UNIQUE KEY uk_mv_transfer (transfer_line_id, movement_type),
    UNIQUE KEY uk_mv_consumption (consumption_line_id, movement_type),
    CONSTRAINT fk_mv_wh FOREIGN KEY (warehouse_id) REFERENCES warehouse (id),
    CONSTRAINT fk_mv_lot FOREIGN KEY (lot_id) REFERENCES stock_lot (id),
    CONSTRAINT fk_mv_operator FOREIGN KEY (operator_id) REFERENCES app_user (id),
    CONSTRAINT fk_mv_receipt_lot FOREIGN KEY (receipt_lot_id) REFERENCES stock_lot (id),
    CONSTRAINT ck_mv_delta CHECK (delta_qty <> 0),
    CONSTRAINT ck_mv_type CHECK (movement_type IN
        ('RECEIPT', 'ISSUE_OUT', 'ISSUE_IN', 'RETURN_OUT', 'RETURN_IN', 'CONSUMPTION', 'CONSUMPTION_VOID')),
    -- 来源列与变动类型必须一一对应，同时保证"恰好一列有值"
    CONSTRAINT ck_mv_source CHECK (
        (movement_type = 'RECEIPT'
            AND receipt_lot_id IS NOT NULL AND transfer_line_id IS NULL AND consumption_line_id IS NULL)
        OR (movement_type IN ('ISSUE_OUT', 'ISSUE_IN', 'RETURN_OUT', 'RETURN_IN')
            AND transfer_line_id IS NOT NULL AND receipt_lot_id IS NULL AND consumption_line_id IS NULL)
        OR (movement_type IN ('CONSUMPTION', 'CONSUMPTION_VOID')
            AND consumption_line_id IS NOT NULL AND receipt_lot_id IS NULL AND transfer_line_id IS NULL)
    )
) ENGINE = InnoDB COMMENT = '库存流水，按流水可重算余额';

-- -------------------------------------------------------------
-- 三、请领与调拨（4 张）
-- -------------------------------------------------------------

-- 一张科室需求单保存一次申请人、科室、提交及审核信息。单头状态概括全部请领行进度。
-- 同单可分批发放。CLOSED 表示停止剩余需求，COMPLETED 表示已满足核准量，
-- 两者都不等同于财务结算。
CREATE TABLE request_order (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    request_no    VARCHAR(32)  NOT NULL                COMMENT '请领单号',
    department_id BIGINT       NOT NULL                COMMENT '申请科室',
    status        VARCHAR(24)  NOT NULL DEFAULT 'DRAFT' COMMENT '状态机见报告 6.1',
    applicant_id  BIGINT       NOT NULL                COMMENT '申请人',
    submitted_at  DATETIME     NULL                    COMMENT '提交时间',
    approver_id   BIGINT       NULL                    COMMENT '审核人',
    approved_at   DATETIME     NULL                    COMMENT '审核时间',
    approve_note  VARCHAR(200) NULL                    COMMENT '审核意见',
    close_reason  VARCHAR(200) NULL                    COMMENT '关单原因',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_request_no (request_no),
    KEY idx_req_dept_status (department_id, status, submitted_at),
    CONSTRAINT fk_req_dept FOREIGN KEY (department_id) REFERENCES department (id),
    CONSTRAINT fk_req_applicant FOREIGN KEY (applicant_id) REFERENCES app_user (id),
    CONSTRAINT fk_req_approver FOREIGN KEY (approver_id) REFERENCES app_user (id),
    CONSTRAINT ck_req_status CHECK (status IN
        ('DRAFT', 'PENDING_APPROVAL', 'REJECTED', 'PENDING_ISSUE',
         'PARTIALLY_ISSUED', 'COMPLETED', 'CLOSED'))
) ENGINE = InnoDB COMMENT = '请领单';

-- 一张申请单中的一种耗材一行。申请量为正，核准量审核前为空，审核后允许为零但不能超过申请量。
-- 以 request_id 和 item_id 限制重复。发放从这里取得上限，按多个调拨明细累计，
-- 而非每次都按原核准量重新发放。
CREATE TABLE request_line (
    id            BIGINT NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    request_id    BIGINT NOT NULL                COMMENT '请领单',
    item_id       BIGINT NOT NULL                COMMENT '耗材',
    requested_qty INT    NOT NULL                COMMENT '申请量',
    approved_qty  INT    NULL                    COMMENT '核准量，审核前可空',
    PRIMARY KEY (id),
    UNIQUE KEY uk_req_line (request_id, item_id),
    KEY idx_req_line_item (item_id),
    CONSTRAINT fk_rl_request FOREIGN KEY (request_id) REFERENCES request_order (id),
    CONSTRAINT fk_rl_item FOREIGN KEY (item_id) REFERENCES item (id),
    CONSTRAINT ck_rl_requested CHECK (requested_qty > 0),
    CONSTRAINT ck_rl_approved CHECK (approved_qty IS NULL OR (approved_qty >= 0 AND approved_qty <= requested_qty))
) ENGINE = InnoDB COMMENT = '请领明细；累计发放量与累计退回量由已过账调拨明细汇总';

-- 一行描述一次从来源库到目标库的发放或退回。两库必须不同。类型给出业务方向，状态决定有无实物影响。
-- 仓库表被引用两次，查询时须为出库方、入库方分别起别名。待处理单可以取消，
-- 已过账动作通过后续业务保留轨迹。
CREATE TABLE transfer (
    id                BIGINT      NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    transfer_no       VARCHAR(32) NOT NULL                COMMENT '调拨单号',
    transfer_type     VARCHAR(16) NOT NULL                COMMENT 'ISSUE 发放 / RETURN 退回',
    from_warehouse_id BIGINT      NOT NULL                COMMENT '来源仓',
    to_warehouse_id   BIGINT      NOT NULL                COMMENT '目标仓',
    status            VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/POSTED/CANCELLED',
    operator_id       BIGINT      NOT NULL                COMMENT '经办人',
    posted_by         BIGINT      NULL                    COMMENT '过账人',
    posted_at         DATETIME    NULL                    COMMENT '过账时间',
    created_at        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_transfer_no (transfer_no),
    KEY idx_tr_from (from_warehouse_id, status, posted_at),
    KEY idx_tr_to (to_warehouse_id, status, posted_at),
    CONSTRAINT fk_tr_from FOREIGN KEY (from_warehouse_id) REFERENCES warehouse (id),
    CONSTRAINT fk_tr_to FOREIGN KEY (to_warehouse_id) REFERENCES warehouse (id),
    CONSTRAINT fk_tr_operator FOREIGN KEY (operator_id) REFERENCES app_user (id),
    CONSTRAINT fk_tr_posted FOREIGN KEY (posted_by) REFERENCES app_user (id),
    CONSTRAINT ck_tr_type CHECK (transfer_type IN ('ISSUE', 'RETURN')),
    CONSTRAINT ck_tr_status CHECK (status IN ('PENDING', 'POSTED', 'CANCELLED')),
    CONSTRAINT ck_tr_same_wh CHECK (from_warehouse_id <> to_warehouse_id),
    CONSTRAINT ck_tr_posted CHECK (
        (status IN ('PENDING', 'CANCELLED') AND posted_by IS NULL AND posted_at IS NULL)
        OR (status = 'POSTED' AND posted_by IS NOT NULL AND posted_at IS NOT NULL)
    )
) ENGINE = InnoDB COMMENT = '调拨单：一次发放或一次退回';

-- 一行关联一个请领行和一个实际批次。
-- 退回时用 original_issue_line_id 关联原发放明细，允许同一来源分多次退。
-- 唯一键把空来源按 0 比较，防止一单同一请领行同批次重复发放，同单不能重复引用相同退回来源。
-- 累计上限由服务在原行锁内检查。
CREATE TABLE transfer_line (
    id                     BIGINT NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    transfer_id            BIGINT NOT NULL                COMMENT '调拨单',
    request_line_id        BIGINT NOT NULL                COMMENT '关联请领明细',
    lot_id                 BIGINT NOT NULL                COMMENT '内部批次',
    quantity               INT    NOT NULL                COMMENT '数量',
    original_issue_line_id BIGINT NULL                    COMMENT '退回必填：原发放明细',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tl_line (transfer_id, request_line_id, lot_id),
    KEY idx_tl_request_line (request_line_id),
    KEY idx_tl_lot (lot_id),
    KEY idx_tl_original (original_issue_line_id),
    CONSTRAINT fk_tl_transfer FOREIGN KEY (transfer_id) REFERENCES transfer (id),
    CONSTRAINT fk_tl_req_line FOREIGN KEY (request_line_id) REFERENCES request_line (id),
    CONSTRAINT fk_tl_lot FOREIGN KEY (lot_id) REFERENCES stock_lot (id),
    CONSTRAINT fk_tl_original FOREIGN KEY (original_issue_line_id) REFERENCES transfer_line (id),
    CONSTRAINT ck_tl_qty CHECK (quantity > 0)
    -- 方向与 original_issue_line_id 的一致性依赖单头 transfer_type，
    -- 无法在行级 CHECK 中跨表判断，由服务层在事务内校验（报告 5.2 节）。
) ENGINE = InnoDB COMMENT = '调拨明细：一条 = 某批次的一次发放/退回';

-- -------------------------------------------------------------
-- 四、消耗与结算（5 张）+ 单号序列
-- -------------------------------------------------------------

-- 用每月第一天的 DATE 代表整月，限制同月重复及非月初日期。可预先创建尚无消耗的月份。
-- 关账改状态并保存人员和时间。开放期可登记，关闭后不能作废原消耗。流程允许关闭后再确认结算，
-- 因此关账不等于已经结算。
CREATE TABLE settlement_period (
    id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    period_month DATE        NOT NULL                COMMENT '账期月份，以当月首日表示',
    status       VARCHAR(16) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/CLOSED',
    closed_by    BIGINT      NULL                    COMMENT '关闭人',
    closed_at    DATETIME    NULL                    COMMENT '关闭时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_period_month (period_month),
    CONSTRAINT fk_period_closed FOREIGN KEY (closed_by) REFERENCES app_user (id),
    CONSTRAINT ck_period_status CHECK (status IN ('OPEN', 'CLOSED')),
    CONSTRAINT ck_period_first_day CHECK (DAYOFMONTH(period_month) = 1),
    CONSTRAINT ck_period_closed CHECK (
        (status = 'OPEN' AND closed_by IS NULL AND closed_at IS NULL)
        OR (status = 'CLOSED' AND closed_by IS NOT NULL AND closed_at IS NOT NULL)
    )
) ENGINE = InnoDB COMMENT = '结算账期';

-- 一行代表科室的一次登记，暂存时不挂账期。确认后归入过账当月，
-- 状态、人员与时间共同说明单据是否生效。
-- 取消针对未过账，作废针对已过账且账期开放。后者保留原账期与原金额，并写回补流水，
-- 财务汇总只取 POSTED。
CREATE TABLE consumption (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    consumption_no VARCHAR(32)  NOT NULL                COMMENT '消耗单号',
    warehouse_id   BIGINT       NOT NULL                COMMENT '二级库',
    period_id      BIGINT       NULL                    COMMENT '账期，过账时确定',
    status         VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/POSTED/VOIDED/CANCELLED',
    created_by     BIGINT       NOT NULL                COMMENT '登记人',
    posted_by      BIGINT       NULL                    COMMENT '过账人',
    posted_at      DATETIME     NULL                    COMMENT '过账时间',
    voided_by      BIGINT       NULL                    COMMENT '作废人',
    voided_at      DATETIME     NULL                    COMMENT '作废时间',
    void_reason    VARCHAR(200) NULL                    COMMENT '作废原因',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_consumption_no (consumption_no),
    KEY idx_cons_period (period_id, status, warehouse_id),
    KEY idx_cons_wh (warehouse_id, posted_at),
    CONSTRAINT fk_cons_wh FOREIGN KEY (warehouse_id) REFERENCES warehouse (id),
    CONSTRAINT fk_cons_period FOREIGN KEY (period_id) REFERENCES settlement_period (id),
    CONSTRAINT fk_cons_created FOREIGN KEY (created_by) REFERENCES app_user (id),
    CONSTRAINT fk_cons_posted FOREIGN KEY (posted_by) REFERENCES app_user (id),
    CONSTRAINT fk_cons_voided FOREIGN KEY (voided_by) REFERENCES app_user (id),
    CONSTRAINT ck_cons_status CHECK (status IN ('PENDING', 'POSTED', 'VOIDED', 'CANCELLED')),
    CONSTRAINT ck_cons_void CHECK (
        (status <> 'VOIDED' AND voided_by IS NULL AND voided_at IS NULL)
        OR (status = 'VOIDED' AND voided_by IS NOT NULL AND voided_at IS NOT NULL)
    )
) ENGINE = InnoDB COMMENT = '消耗单；过账时归属账期';

-- 同一张消耗单每批次一行。过账时从入库批次复制单价，数量乘单价后四舍五入到分，随后用行金额汇总。
-- 价格快照与金额成对出现。已保存的行金额属于受约束的冗余，数据库检查公式，
-- 跨表的单价来源仍靠服务取值和核对查询。
CREATE TABLE consumption_line (
    id                  BIGINT        NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    consumption_id      BIGINT        NOT NULL                COMMENT '消耗单',
    lot_id              BIGINT        NOT NULL                COMMENT '内部批次',
    quantity            INT           NOT NULL                COMMENT '消耗量',
    unit_price_snapshot DECIMAL(12,4) NULL                    COMMENT '单价快照，过账时复制',
    line_amount         DECIMAL(18,2) NULL                    COMMENT '明细金额，过账时计算',
    PRIMARY KEY (id),
    UNIQUE KEY uk_cons_line (consumption_id, lot_id),
    KEY idx_cons_line_lot (lot_id),
    CONSTRAINT fk_cl_cons FOREIGN KEY (consumption_id) REFERENCES consumption (id),
    CONSTRAINT fk_cl_lot FOREIGN KEY (lot_id) REFERENCES stock_lot (id),
    CONSTRAINT ck_cl_qty CHECK (quantity > 0),
    -- 待确认行两列都为 NULL；过账后两列必须同时有值，且金额 = 数量 × 快照单价（四舍五入到分）。
    CONSTRAINT ck_cl_amount CHECK (
        (unit_price_snapshot IS NULL AND line_amount IS NULL)
        OR (unit_price_snapshot IS NOT NULL AND unit_price_snapshot >= 0
            AND line_amount IS NOT NULL
            AND line_amount = ROUND(quantity * unit_price_snapshot, 2))
    )
) ENGINE = InnoDB COMMENT = '消耗明细';

-- 一行是一份已确认凭证，保存 JS 编号、所属账期、确认信息及金额。预览结果不落到这里。
-- period_id 唯一，账期与结算单关系为一对零或一。
-- total_amount 必须与实纳消耗行之和一致，由结算事务写入，月结过程负责复核。
CREATE TABLE settlement (
    id             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    period_id      BIGINT        NOT NULL                COMMENT '账期，一个账期一张',
    settlement_no  VARCHAR(32)   NOT NULL                COMMENT '结算单号',
    status         VARCHAR(16)   NOT NULL DEFAULT 'CONFIRMED' COMMENT '本原型只存已确认单',
    confirmed_by   BIGINT        NOT NULL                COMMENT '确认人',
    confirmed_at   DATETIME      NOT NULL                COMMENT '确认时间',
    total_amount   DECIMAL(18,2) NOT NULL                COMMENT '有效消耗明细金额之和',
    PRIMARY KEY (id),
    UNIQUE KEY uk_settlement_period (period_id),
    UNIQUE KEY uk_settlement_no (settlement_no),
    CONSTRAINT fk_settlement_period FOREIGN KEY (period_id) REFERENCES settlement_period (id),
    CONSTRAINT fk_settlement_user FOREIGN KEY (confirmed_by) REFERENCES app_user (id),
    CONSTRAINT ck_settlement_status CHECK (status IN ('CONFIRMED')),
    CONSTRAINT ck_settlement_amount CHECK (total_amount >= 0)
) ENGINE = InnoDB COMMENT = '月度结算单';

-- 一行是某个结算单对一条历史消耗行的引用。无需重复保存科室、批次和单价。
-- consumption_line_id 全表唯一，跨单也不能重结。两个外键只证明记录存在，
-- 触发器另查消耗状态及两端账期是否吻合。
CREATE TABLE settlement_line (
    id                 BIGINT NOT NULL AUTO_INCREMENT COMMENT '内部标识',
    settlement_id      BIGINT NOT NULL                COMMENT '结算单',
    consumption_line_id BIGINT NOT NULL               COMMENT '原消耗明细，仅能结算一次',
    PRIMARY KEY (id),
    UNIQUE KEY uk_settlement_line (consumption_line_id),
    KEY idx_settlement_line_settlement (settlement_id),
    CONSTRAINT fk_sl_settlement FOREIGN KEY (settlement_id) REFERENCES settlement (id),
    CONSTRAINT fk_sl_cons_line FOREIGN KEY (consumption_line_id) REFERENCES consumption_line (id)
) ENGINE = InnoDB COMMENT = '结算明细';

-- 一行是某个业务前缀在某一天的下一个序数。前缀与日期联合主键把不同类型、不同日期的取号请求分开。
-- RK 入库、SQ 请领、DB 调拨、XH 消耗、JS 结算。服务在单据事务内取号，
-- 业务表用自己的唯一单号保护，这里没有向单头的外键。
CREATE TABLE doc_sequence (
    seq_key  VARCHAR(16) NOT NULL COMMENT '单号前缀',
    seq_date DATE        NOT NULL COMMENT '序号所属日期',
    next_val INT         NOT NULL COMMENT '下一个可用序号',
    PRIMARY KEY (seq_key, seq_date)
) ENGINE = InnoDB COMMENT = '单号序列，事务内 SELECT ... FOR UPDATE 自增';

-- -------------------------------------------------------------
-- 五、补建前向引用外键
-- stock_movement 建表时 transfer_line / consumption_line 尚未创建，
-- 两条来源外键必须等被引用表就绪后再补，否则建表即报 1215。
-- -------------------------------------------------------------
ALTER TABLE stock_movement
    ADD CONSTRAINT fk_mv_transfer_line
        FOREIGN KEY (transfer_line_id) REFERENCES transfer_line (id),
    ADD CONSTRAINT fk_mv_consumption_line
        FOREIGN KEY (consumption_line_id) REFERENCES consumption_line (id);

ALTER TABLE warehouse
    ADD UNIQUE KEY uk_single_central ((CASE WHEN warehouse_type = 'CENTRAL' THEN 1 ELSE NULL END));

ALTER TABLE stock_movement
    ADD CONSTRAINT ck_mv_sign CHECK (
      (movement_type IN ('RECEIPT','ISSUE_IN','RETURN_IN','CONSUMPTION_VOID') AND delta_qty > 0)
      OR (movement_type IN ('ISSUE_OUT','RETURN_OUT','CONSUMPTION') AND delta_qty < 0)
    );

ALTER TABLE consumption
    ADD CONSTRAINT ck_consumption_posted CHECK (
      (status IN ('PENDING','CANCELLED') AND period_id IS NULL AND posted_by IS NULL AND posted_at IS NULL)
      OR (status IN ('POSTED','VOIDED') AND period_id IS NOT NULL AND posted_by IS NOT NULL AND posted_at IS NOT NULL)
    );

-- 发放行按单、请领行和批次去重。退回按原发放行区分，同一来源在本单只出现一次。
ALTER TABLE transfer_line
    ADD UNIQUE KEY uk_tl_source (transfer_id, request_line_id, lot_id, (COALESCE(original_issue_line_id,0))),
    ADD UNIQUE KEY uk_return_source (transfer_id, original_issue_line_id);
ALTER TABLE transfer_line DROP INDEX uk_tl_line;
