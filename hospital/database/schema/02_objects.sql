-- 补建第 20 张表 item_audit，定义三个调用者权限视图，
-- 安装两个行级触发器和一个核对过程。
-- 新库建表后或旧库完成完整性迁移后执行。重复部署保留审计记录。
USE hospital_qa;
-- 每行保存一次实际属性变化的前后 JSON 和连接身份。它由更新触发器自动写入，
-- 不要求控制器另发一条 SQL。
-- 同一耗材对应多次变更。共享账号难以区分具体操作者，若需个人级审计还要保存应用 uid。
CREATE TABLE IF NOT EXISTS item_audit (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '审计标识',
    item_id BIGINT NOT NULL COMMENT '对应的耗材',
    changed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '修改时间',
    db_account VARCHAR(288) NOT NULL COMMENT '发出变更的数据库账号',
    old_values JSON NOT NULL COMMENT '修改前的目录属性',
    new_values JSON NOT NULL COMMENT '修改后的目录属性',
    PRIMARY KEY (id),
    KEY idx_audit_time (item_id, changed_at),
    CONSTRAINT fk_audit_item FOREIGN KEY (item_id) REFERENCES item(id)
) ENGINE=InnoDB COMMENT='耗材目录修改审计';

-- 按仓库和批次联结耗材与到货价，保留实物余额。仓库停用或批次过期时，可用量归零，到期当天仍可用。
CREATE OR REPLACE SQL SECURITY INVOKER VIEW v_stock_available AS
SELECT b.warehouse_id, w.warehouse_name, w.warehouse_type, w.department_id,
       b.lot_id, l.item_id, i.item_code, i.item_name, i.unit, l.manufacturer_lot_no,
       l.expiry_date, l.agreed_unit_price, b.on_hand_qty, b.updated_at,
       CASE WHEN w.status='ENABLED' AND l.expiry_date >= CURRENT_DATE THEN b.on_hand_qty ELSE 0 END AS usable_qty
FROM stock_balance b JOIN warehouse w ON w.id=b.warehouse_id
JOIN stock_lot l ON l.id=b.lot_id JOIN item i ON i.id=l.item_id;

-- 按请领明细汇总已过账的发放和退回。可发放状态下，
-- 视图的 pending_qty 表示核准量减已发量。
-- 建单还要扣除待处理发放占用，
-- 该占用量由 RequisitionMapper.listRequestLines 的 pendingQty 返回。
CREATE OR REPLACE SQL SECURITY INVOKER VIEW v_request_progress AS
SELECT ro.request_no, ro.department_id, ro.status, rl.id AS request_line_id, rl.item_id,
       rl.requested_qty, rl.approved_qty,
       COALESCE(SUM(CASE WHEN t.transfer_type='ISSUE' THEN tl.quantity END),0) AS issued_qty,
       COALESCE(SUM(CASE WHEN t.transfer_type='RETURN' THEN tl.quantity END),0) AS returned_qty,
       CASE WHEN ro.status IN ('PENDING_ISSUE','PARTIALLY_ISSUED')
            THEN rl.approved_qty - COALESCE(SUM(CASE WHEN t.transfer_type='ISSUE' THEN tl.quantity END),0)
            ELSE 0 END AS pending_qty
FROM request_order ro JOIN request_line rl ON rl.request_id=ro.id
LEFT JOIN transfer_line tl ON tl.request_line_id=rl.id
LEFT JOIN transfer t ON t.id=tl.transfer_id AND t.status='POSTED'
GROUP BY ro.id, rl.id;

-- 按账期、科室汇总已过账消耗，左连接结算关联以区分已纳入的金额和待结算金额。行数按消耗明细统计。
CREATE OR REPLACE SQL SECURITY INVOKER VIEW v_monthly_department AS
SELECT c.period_id, p.period_month, d.id AS department_id, d.dept_name,
       COUNT(*) AS line_count, SUM(cl.line_amount) AS amount,
       SUM(CASE WHEN sl.id IS NULL THEN cl.line_amount ELSE 0 END) AS pending_amount
FROM consumption c JOIN consumption_line cl ON cl.consumption_id=c.id
JOIN settlement_period p ON p.id=c.period_id
JOIN warehouse w ON w.id=c.warehouse_id JOIN department d ON d.id=w.department_id
LEFT JOIN settlement_line sl ON sl.consumption_line_id=cl.id
WHERE c.status='POSTED'
GROUP BY c.period_id,p.period_month,d.id,d.dept_name;

DROP TRIGGER IF EXISTS trg_item_audit;
DROP TRIGGER IF EXISTS trg_settlement_line_guard;
DROP PROCEDURE IF EXISTS sp_reconcile_month;
DELIMITER $$
-- 逐行比较更新前后的目录属性，仅在内容改变时记录两份快照。USER() 记录数据库连接身份，
-- 业务登录用户另由会话标识。
CREATE TRIGGER trg_item_audit AFTER UPDATE ON item FOR EACH ROW
BEGIN
    DECLARE before_row JSON;
    DECLARE after_row JSON;
    SET before_row = JSON_OBJECT('code',OLD.item_code,'category',OLD.category_id,
        'name',OLD.item_name,'spec',OLD.spec,'unit',OLD.unit,'manufacturer',OLD.manufacturer,'status',OLD.status);
    SET after_row = JSON_OBJECT('code',NEW.item_code,'category',NEW.category_id,
        'name',NEW.item_name,'spec',NEW.spec,'unit',NEW.unit,'manufacturer',NEW.manufacturer,'status',NEW.status);
    IF before_row <> after_row THEN
        INSERT INTO item_audit (item_id,db_account,old_values,new_values)
        VALUES (NEW.id, USER(), before_row, after_row);
    END IF;
END$$

-- 结算归属校验：结算明细只能引用“已过账且账期与结算单一致”的消耗明细。
-- 应用层已按此口径挑选明细；触发器兜底，防止绕过应用写入跨账期或未过账/已作废/已取消的消耗。
-- 沿 NEW 中的两个外键分别回查消耗单和结算单，
-- 出现状态或账期冲突就以 45000 拒绝本次插入。
CREATE TRIGGER trg_settlement_line_guard BEFORE INSERT ON settlement_line FOR EACH ROW
BEGIN
    DECLARE v_status VARCHAR(16);
    DECLARE v_cons_period BIGINT;
    DECLARE v_settle_period BIGINT;
    SELECT c.status, c.period_id INTO v_status, v_cons_period
    FROM consumption_line cl JOIN consumption c ON c.id=cl.consumption_id
    WHERE cl.id=NEW.consumption_line_id;
    SELECT s.period_id INTO v_settle_period FROM settlement s WHERE s.id=NEW.settlement_id;
    IF v_status IS NULL OR v_status <> 'POSTED' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='结算明细只能引用已过账的消耗明细';
    END IF;
    IF v_cons_period IS NULL OR v_settle_period IS NULL OR v_cons_period <> v_settle_period THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='消耗明细账期与结算单账期不一致';
    END IF;
END$$

-- month_start 传账期首日只核对单月；传 NULL 核对全部账期（q09 使用）。
-- 有效消耗 = 已过账消耗明细；金额异常（缺单价/金额或金额公式不符）计入 missing_prices。
-- 先校验月份，再分别按账期和结算单汇总，避免两组明细直接联接造成金额重复。
-- 返回核对结果供定位异常，过程不改动消耗和结算数据。
CREATE PROCEDURE sp_reconcile_month(IN month_start DATE)
SQL SECURITY INVOKER READS SQL DATA
BEGIN
    IF month_start IS NOT NULL AND (DAY(month_start) <> 1 OR NOT EXISTS
       (SELECT 1 FROM settlement_period WHERE period_month=month_start)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请传入已有账期的首日，或 NULL 核对全部账期';
    END IF;
    -- 从账期出发保留尚无结算单的月份，分别对照有效消耗、实际纳入的明细和结算单头。
    SELECT p.period_month, p.status, s.settlement_no,
           COALESCE(a.amount,0) AS consumed_amount, COALESCE(a.pending,0) AS pending_amount,
           COALESCE(b.included,0) AS included_amount, s.total_amount AS confirmed_amount,
           COALESCE(a.amount,0)-COALESCE(s.total_amount,0) AS difference,
           CASE WHEN COALESCE(b.invalid_lines,0)>0 OR COALESCE(a.missing_prices,0)>0 THEN '异常明细'
                WHEN s.id IS NULL AND COALESCE(a.line_count,0)=0 THEN '无有效消耗'
                WHEN s.id IS NULL THEN '待结算'
                WHEN a.pending_lines=0 AND p.status='CLOSED'
                     AND a.amount=b.included AND s.total_amount=b.included THEN '一致'
                ELSE '差异' END AS check_result
    FROM settlement_period p
    LEFT JOIN settlement s ON s.period_id=p.id
    LEFT JOIN (
        SELECT c.period_id, COUNT(*) AS line_count, SUM(cl.line_amount) AS amount,
               SUM(sl.id IS NULL) AS pending_lines,
               SUM(cl.unit_price_snapshot IS NULL OR cl.line_amount IS NULL
                   OR cl.line_amount <> ROUND(cl.quantity*cl.unit_price_snapshot,2)) AS missing_prices,
               SUM(IF(sl.id IS NULL,cl.line_amount,0)) AS pending
        FROM consumption c JOIN consumption_line cl ON cl.consumption_id=c.id
        JOIN settlement_period ap ON ap.id=c.period_id
        LEFT JOIN settlement_line sl ON sl.consumption_line_id=cl.id
        WHERE c.status='POSTED' AND (month_start IS NULL OR ap.period_month=month_start)
        GROUP BY c.period_id
    ) a ON a.period_id=p.id
    LEFT JOIN (
        SELECT sl.settlement_id, SUM(cl.line_amount) AS included,
               SUM(c.status<>'POSTED' OR NOT (c.period_id <=> st.period_id)
                   OR cl.unit_price_snapshot IS NULL OR cl.line_amount IS NULL
                   OR cl.line_amount <> ROUND(cl.quantity*cl.unit_price_snapshot,2)) AS invalid_lines
        FROM settlement_line sl JOIN settlement st ON st.id=sl.settlement_id
        JOIN settlement_period sp ON sp.id=st.period_id
        JOIN consumption_line cl ON cl.id=sl.consumption_line_id
        JOIN consumption c ON c.id=cl.consumption_id
        WHERE month_start IS NULL OR sp.period_month=month_start
        GROUP BY sl.settlement_id
    ) b ON b.settlement_id=s.id
    WHERE month_start IS NULL OR p.period_month=month_start
    ORDER BY p.period_month;
END$$
DELIMITER ;
