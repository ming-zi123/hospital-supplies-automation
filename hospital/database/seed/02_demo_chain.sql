-- 依赖第一份种子数据，直接插入请领、分批发放、消耗、退回及结算事实并推进单号。
-- =============================================================
-- 演示业务链：请领 25 → 核准 20 → 发 12 + 发 8 → 耗 12 → 退 3 → 月结
-- 执行完毕后：中心库 83 件、骨科二级库 5 件、结算 30.00 元
-- 对应报告 第 8 节演示脚本、表 8（数据一致性核对）
-- 依赖：01_seed.sql 已执行
-- =============================================================
USE hospital_qa;
SET @demo = DATE_FORMAT(CURRENT_DATE,'%Y-%m-01') - INTERVAL 1 MONTH + INTERVAL 9 DAY;
START TRANSACTION;

-- 1) 骨科请领 25 件，中心库核准 20 件
INSERT INTO request_order (id, request_no, department_id, status, applicant_id, submitted_at,
                           approver_id, approved_at, approve_note, created_at) VALUES
    (1, CONCAT('SQ', DATE_FORMAT(@demo,'%Y%m%d'), '0001'), 1, 'PENDING_ISSUE', 2, TIMESTAMP(@demo,'09:30:00'),
     3, TIMESTAMP(@demo,'10:00:00'), '库存受限，核准 20 件', TIMESTAMP(@demo,'09:30:00'));

INSERT INTO request_line (id, request_id, item_id, requested_qty, approved_qty) VALUES
    (1, 1, 1, 25, 20);

-- 2) 第一次发放 12 件
INSERT INTO transfer (id, transfer_no, transfer_type, from_warehouse_id, to_warehouse_id,
                      status, operator_id, posted_by, posted_at, created_at) VALUES
    (1, CONCAT('DB', DATE_FORMAT(@demo,'%Y%m%d'), '0001'), 'ISSUE', 1, 2, 'POSTED', 3, 3, TIMESTAMP(@demo,'10:30:00'), TIMESTAMP(@demo,'10:20:00'));

INSERT INTO transfer_line (id, transfer_id, request_line_id, lot_id, quantity, original_issue_line_id) VALUES
    (1, 1, 1, 1, 12, NULL);

INSERT INTO stock_balance (warehouse_id, lot_id, on_hand_qty, updated_at) VALUES
    (2, 1, 0, TIMESTAMP(@demo,'10:20:00'));
UPDATE stock_balance SET on_hand_qty = 88, updated_at = TIMESTAMP(@demo,'10:30:00') WHERE warehouse_id = 1 AND lot_id = 1;
UPDATE stock_balance SET on_hand_qty = 12, updated_at = TIMESTAMP(@demo,'10:30:00') WHERE warehouse_id = 2 AND lot_id = 1;

INSERT INTO stock_movement (warehouse_id, lot_id, movement_type, delta_qty, posted_at, operator_id, transfer_line_id) VALUES
    (1, 1, 'ISSUE_OUT', -12, TIMESTAMP(@demo,'10:30:00'), 3, 1),
    (2, 1, 'ISSUE_IN',   12, TIMESTAMP(@demo,'10:30:00'), 3, 1);

UPDATE request_order SET status = 'PARTIALLY_ISSUED' WHERE id = 1;

-- 3) 第二次发放 8 件，请领完成
INSERT INTO transfer (id, transfer_no, transfer_type, from_warehouse_id, to_warehouse_id,
                      status, operator_id, posted_by, posted_at, created_at) VALUES
    (2, CONCAT('DB', DATE_FORMAT(@demo,'%Y%m%d'), '0002'), 'ISSUE', 1, 2, 'POSTED', 3, 3, TIMESTAMP(@demo,'14:00:00'), TIMESTAMP(@demo,'13:50:00'));

INSERT INTO transfer_line (id, transfer_id, request_line_id, lot_id, quantity, original_issue_line_id) VALUES
    (2, 2, 1, 1, 8, NULL);

UPDATE stock_balance SET on_hand_qty = 80, updated_at = TIMESTAMP(@demo,'14:00:00') WHERE warehouse_id = 1 AND lot_id = 1;
UPDATE stock_balance SET on_hand_qty = 20, updated_at = TIMESTAMP(@demo,'14:00:00') WHERE warehouse_id = 2 AND lot_id = 1;

INSERT INTO stock_movement (warehouse_id, lot_id, movement_type, delta_qty, posted_at, operator_id, transfer_line_id) VALUES
    (1, 1, 'ISSUE_OUT', -8, TIMESTAMP(@demo,'14:00:00'), 3, 2),
    (2, 1, 'ISSUE_IN',    8, TIMESTAMP(@demo,'14:00:00'), 3, 2);

UPDATE request_order SET status = 'COMPLETED' WHERE id = 1;

-- 4) 科室消耗 12 件，过账时确定账期并快照单价
INSERT INTO consumption (id, consumption_no, warehouse_id, period_id, status,
                         created_by, posted_by, posted_at, created_at) VALUES
    (1, CONCAT('XH', DATE_FORMAT(@demo,'%Y%m%d'), '0001'), 2, 1, 'POSTED', 2, 2, TIMESTAMP(@demo,'16:00:00'), TIMESTAMP(@demo,'15:50:00'));

INSERT INTO consumption_line (id, consumption_id, lot_id, quantity, unit_price_snapshot, line_amount) VALUES
    (1, 1, 1, 12, 2.5000, 30.00);

UPDATE stock_balance SET on_hand_qty = 8, updated_at = TIMESTAMP(@demo,'16:00:00') WHERE warehouse_id = 2 AND lot_id = 1;

INSERT INTO stock_movement (warehouse_id, lot_id, movement_type, delta_qty, posted_at, operator_id, consumption_line_id) VALUES
    (2, 1, 'CONSUMPTION', -12, TIMESTAMP(@demo,'16:00:00'), 2, 1);

-- 5) 退回 3 件未用耗材，引用原发放明细
INSERT INTO transfer (id, transfer_no, transfer_type, from_warehouse_id, to_warehouse_id,
                      status, operator_id, posted_by, posted_at, created_at) VALUES
    (3, CONCAT('DB', DATE_FORMAT(@demo,'%Y%m%d'), '0003'), 'RETURN', 2, 1, 'POSTED', 2, 3, TIMESTAMP(@demo,'17:00:00'), TIMESTAMP(@demo,'16:50:00'));

INSERT INTO transfer_line (id, transfer_id, request_line_id, lot_id, quantity, original_issue_line_id) VALUES
    (3, 3, 1, 1, 3, 1);

UPDATE stock_balance SET on_hand_qty = 83, updated_at = TIMESTAMP(@demo,'17:00:00') WHERE warehouse_id = 1 AND lot_id = 1;
UPDATE stock_balance SET on_hand_qty = 5, updated_at = TIMESTAMP(@demo,'17:00:00') WHERE warehouse_id = 2 AND lot_id = 1;

INSERT INTO stock_movement (warehouse_id, lot_id, movement_type, delta_qty, posted_at, operator_id, transfer_line_id) VALUES
    (2, 1, 'RETURN_OUT', -3, TIMESTAMP(@demo,'17:00:00'), 3, 3),
    (1, 1, 'RETURN_IN',   3, TIMESTAMP(@demo,'17:00:00'), 3, 3);

-- 6) 关闭演示账期并确认结算单
UPDATE settlement_period SET status = 'CLOSED', closed_by = 4, closed_at = TIMESTAMP(@demo + INTERVAL 1 DAY,'09:00:00') WHERE id = 1;

INSERT INTO settlement (id, period_id, settlement_no, status, confirmed_by, confirmed_at, total_amount) VALUES
    (1, 1, CONCAT('JS', DATE_FORMAT(@demo,'%Y%m%d'), '0001'), 'CONFIRMED', 4, TIMESTAMP(@demo + INTERVAL 1 DAY,'10:00:00'), 30.00);

INSERT INTO settlement_line (id, settlement_id, consumption_line_id) VALUES
    (1, 1, 1);

-- 7) 推进单号序列到演示链之后的可用值
UPDATE doc_sequence SET next_val = 2 WHERE seq_key = 'SQ' AND seq_date = @demo;
UPDATE doc_sequence SET next_val = 4 WHERE seq_key = 'DB' AND seq_date = @demo;
UPDATE doc_sequence SET next_val = 2 WHERE seq_key = 'XH' AND seq_date = @demo;
UPDATE doc_sequence SET next_val = 2 WHERE seq_key = 'JS' AND seq_date = @demo;

COMMIT;
