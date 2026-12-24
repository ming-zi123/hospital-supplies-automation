-- 填充科室、库房、用户和耗材等档案，准备账期和已过账的入库记录。批次 1 初始 100 件，
-- 单价 2.50 元。
-- =============================================================
-- 演示基础数据：档案 + 账号 + 一个已过账入库单
-- 对应报告 表 1（数据需求）、表 2（实体粒度）
-- 演示口径：件（最小发放单位）、约定单价 2.50 元、初始 100 件
-- =============================================================
USE hospital_qa;
SET @month = CAST(DATE_FORMAT(CURRENT_DATE,'%Y-%m-01') AS DATE);
SET @demo = @month - INTERVAL 1 MONTH + INTERVAL 9 DAY;
START TRANSACTION;

-- 科室
INSERT INTO department (id, dept_code, dept_name, status) VALUES
    (1, 'GK',  '骨科',    'ENABLED'),
    (2, 'XNK', '心内科',  'ENABLED'),
    (3, 'SSS', '手术室',  'ENABLED'),
    (4, 'ICU', '重症医学科', 'ENABLED');

-- 仓库：1 个中心库 + 每科室 1 个二级库
INSERT INTO warehouse (id, warehouse_code, warehouse_name, warehouse_type, department_id) VALUES
    (1, 'CK01',    '中心库',       'CENTRAL', NULL),
    (2, 'CK-GK',   '骨科二级库',   'SUB', 1),
    (3, 'CK-XNK',  '心内科二级库', 'SUB', 2),
    (4, 'CK-SSS',  '手术室二级库', 'SUB', 3),
    (5, 'CK-ICU',  '重症医学科二级库', 'SUB', 4);

-- 仅供本机测试使用的四个角色。
INSERT INTO app_user (id, login_name, password_hash, display_name, role, department_id) VALUES
    (1, 'admin',    SHA2('__QA_LOGIN_SECRET__',256), '系统管理员',   'ADMIN',   NULL),
    (2, 'gk_user',  SHA2('__QA_LOGIN_SECRET__',256), '骨科请领员',   'DEPT',    1),
    (3, 'ck_admin', SHA2('__QA_LOGIN_SECRET__',256), '中心库管理员', 'CENTRAL', NULL),
    (4, 'finance',  SHA2('__QA_LOGIN_SECRET__',256), '财务人员',     'FINANCE', NULL);

-- 耗材分类与目录
INSERT INTO item_category (id, category_code, category_name) VALUES
    (1, 'HC', '医用耗材'),
    (2, 'GZ', '高值耗材');

INSERT INTO item (id, category_id, item_code, item_name, spec, unit, manufacturer, status) VALUES
    (1, 1, 'HC-0001', '一次性使用无菌注射器', '5ml', '件', '康泰医疗', 'ENABLED'),
    (2, 1, 'HC-0002', '医用棉签',             '10cm', '件', '康泰医疗', 'ENABLED'),
    (3, 2, 'GZ-0001', '静脉留置针',           '24G',  '件', '安泰生物', 'DISABLED');

-- 账期：1 个历史已关闭、2 个开放（当月供演示，次月预开）
INSERT INTO settlement_period (id, period_month, status, closed_by, closed_at) VALUES
    (1, @month - INTERVAL 1 MONTH, 'CLOSED', 4, TIMESTAMP(@demo + INTERVAL 1 DAY,'09:00:00')),
    (2, @month, 'OPEN',   NULL, NULL),
    (3, @month + INTERVAL 1 MONTH, 'OPEN',   NULL, NULL);

-- 入库单 + 批次（100 件，2.50 元，次年到期）
INSERT INTO receipt (id, receipt_no, warehouse_id, supplier_doc_no, status, created_by, posted_by, posted_at, created_at) VALUES
    (1, CONCAT('RK', DATE_FORMAT(@demo,'%Y%m%d'), '0001'), 1, 'QA-SUP-01', 'POSTED', 3, 3, TIMESTAMP(@demo,'09:10:00'), TIMESTAMP(@demo,'09:00:00'));

INSERT INTO stock_lot (id, receipt_id, item_id, manufacturer_lot_no, expiry_date, received_qty, agreed_unit_price, created_at) VALUES
    (1, 1, 1, 'QA-SYR-01', @demo + INTERVAL 1 YEAR, 100, 2.5000, TIMESTAMP(@demo,'09:00:00')),
    (2, 1, 2, 'QA-SWAB-01', @demo + INTERVAL 6 MONTH,  50, 0.8000, TIMESTAMP(@demo,'09:00:00'));

-- 中心库批次余额与入库流水
INSERT INTO stock_balance (warehouse_id, lot_id, on_hand_qty, updated_at) VALUES
    (1, 1, 100, TIMESTAMP(@demo,'09:10:00')),
    (1, 2,  50, TIMESTAMP(@demo,'09:10:00'));

INSERT INTO stock_movement (warehouse_id, lot_id, movement_type, delta_qty, posted_at, operator_id, receipt_lot_id) VALUES
    (1, 1, 'RECEIPT', 100, TIMESTAMP(@demo,'09:10:00'), 3, 1),
    (1, 2, 'RECEIPT',  50, TIMESTAMP(@demo,'09:10:00'), 3, 2);

-- 单号序列
INSERT INTO doc_sequence (seq_key, seq_date, next_val) VALUES
    ('RK', @demo, 2),
    ('SQ', @demo, 1),
    ('DB', @demo, 1),
    ('XH', @demo, 1),
    ('JS', @demo, 1);

COMMIT;
