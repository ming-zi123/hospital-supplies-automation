-- 当前可以继续操作的测试单据。所有样例都在独立实例生成，不读取原库。
USE hospital_qa;
START TRANSACTION;
INSERT INTO app_user (id, login_name, password_hash, display_name, role, department_id, status) VALUES
 (5,'xnk_user',SHA2('__QA_LOGIN_SECRET__',256),'心内科请领员','DEPT',2,'ENABLED'),
 (6,'qa_disabled',SHA2('__QA_LOGIN_SECRET__',256),'已停用测试用户','DEPT',3,'DISABLED');

INSERT INTO item (id,category_id,item_code,item_name,spec,unit,manufacturer,status) VALUES
 (4,1,'QA-0004','医用纱布','8层','包','测试供应商','ENABLED'),
 (5,1,'QA-0005','检查手套','M','双','测试供应商','ENABLED'),
 (6,2,'QA-0006','测试导管','12Fr','支','测试供应商','ENABLED');

-- 过期与当天到期用同一种耗材，便于比较可用量。另有一张待过账入库单。
INSERT INTO receipt (id,receipt_no,warehouse_id,supplier_doc_no,status,created_by,posted_by,posted_at,created_at) VALUES
 (2,'QA-RK-002',1,'QA-SUP-02','POSTED',3,3,CURRENT_DATE - INTERVAL 5 DAY,CURRENT_DATE - INTERVAL 6 DAY),
 (3,'QA-RK-003',1,'QA-SUP-03','PENDING',3,NULL,NULL,NOW());
INSERT INTO stock_lot (id,receipt_id,item_id,manufacturer_lot_no,expiry_date,received_qty,agreed_unit_price,created_at) VALUES
 (3,2,4,'QA-EXPIRED',CURRENT_DATE - INTERVAL 1 DAY,7,1.2000,CURRENT_DATE - INTERVAL 6 DAY),
 (4,2,4,'QA-TODAY',CURRENT_DATE,9,1.2000,CURRENT_DATE - INTERVAL 6 DAY),
 (5,2,4,'QA-VALID',CURRENT_DATE + INTERVAL 180 DAY,30,1.2500,CURRENT_DATE - INTERVAL 6 DAY),
 (6,3,5,'QA-PENDING',CURRENT_DATE + INTERVAL 1 YEAR,60,0.7500,NOW());
INSERT INTO stock_balance (warehouse_id,lot_id,on_hand_qty,updated_at)
 SELECT 1,id,received_qty,CURRENT_DATE - INTERVAL 5 DAY FROM stock_lot WHERE receipt_id=2;
INSERT INTO stock_movement (warehouse_id,lot_id,movement_type,delta_qty,posted_at,operator_id,receipt_lot_id)
 SELECT 1,id,'RECEIPT',received_qty,CURRENT_DATE - INTERVAL 5 DAY,3,id FROM stock_lot WHERE receipt_id=2;

INSERT INTO request_order (id,request_no,department_id,status,applicant_id,submitted_at,approver_id,approved_at) VALUES
 (2,'QA-SQ-002',1,'DRAFT',2,NULL,NULL,NULL),
 (3,'QA-SQ-003',1,'PENDING_APPROVAL',2,NOW(),NULL,NULL),
 (4,'QA-SQ-004',1,'PENDING_ISSUE',2,NOW(),3,NOW()),
 (5,'QA-SQ-005',2,'PENDING_APPROVAL',5,NOW(),NULL,NULL);
INSERT INTO request_line (id,request_id,item_id,requested_qty,approved_qty) VALUES
 (2,2,2,6,NULL),(3,3,1,10,NULL),(4,4,1,15,10),(5,5,2,12,NULL);
-- 已核准 10 件，待过账占用 4 件，最多再建 6 件的发放单。
INSERT INTO transfer (id,transfer_no,transfer_type,from_warehouse_id,to_warehouse_id,status,operator_id)
 VALUES (4,'QA-DB-004','ISSUE',1,2,'PENDING',3);
INSERT INTO transfer_line (id,transfer_id,request_line_id,lot_id,quantity)
 VALUES (4,4,4,1,4);
-- 待确认不扣库存，供验证关账限制。
INSERT INTO consumption (id,consumption_no,warehouse_id,status,created_by)
 VALUES (2,'QA-XH-002',2,'PENDING',2);
INSERT INTO consumption_line (id,consumption_id,lot_id,quantity) VALUES (2,2,1,2);
COMMIT;
