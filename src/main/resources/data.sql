---- 영업 주문/출고 요청서(Sales Orders) 데이터 삽입
--INSERT INTO sales_order (
--    so_number,
--    from_warehouse_code,
--    to_warehouse_code,
--    status,
--    requested_at,
--    shipped_at,
--    delivered_at,
--    requested_by,
--    approved_by,
--    total_amount,
--    note,
--    created_at,
--    updated_at
--) VALUES
--('SO-2026-0001', 'WH-BR-001', 'WH-HQ-001', 'DELIVERED', '2026-04-20', '2026-04-21', '2026-04-22', 'BR003', 'HQ001', 535000, '정상 도착 완료', NOW(), NOW()),
--('SO-2026-0002', 'WH-BR-001', 'WH-HQ-001', 'SHIPPED', '2026-05-15', '2026-05-16', NULL, 'BR003', 'HQ001', 590000, '도착 확인 대기', NOW(), NOW()),
--('SO-2026-0003', 'WH-BR-001', 'WH-HQ-001', 'APPROVED', '2026-05-22', NULL, NULL, 'BR002', 'HQ001', 1258000, '정민수 정비사 모바일 등록 출고 대기', NOW(), NOW()),
--('SO-2026-0004', 'WH-BR-001', 'WH-HQ-001', 'REQUESTED', '2026-05-25', NULL, NULL, 'BR003', NULL, 255000, '본사 검토 대기', NOW(), NOW())
--ON CONFLICT (so_number) DO UPDATE SET
--    status = EXCLUDED.status,
--    total_amount = EXCLUDED.total_amount,
--    note = EXCLUDED.note,
--    updated_at = NOW();

-- 영업 주문/출고 요청서(Sales Orders) 데이터 삽입 (Entity 규격 최적화)
INSERT INTO sales_order (
    id,
    so_number,
    from_warehouse_code,
    from_warehouse_name,
    to_warehouse_code,
    to_warehouse_name,
    status,
    requested_at,
    shipped_at,
    delivered_at,
    requested_by,
    requested_name,
    approved_by,
    approved_name,
    total_amount,
    note,
    reject_cause,
    reject_note,
    created_at,
    updated_at
) VALUES
(DEFAULT, 'SO-2026-0001', 'WH-BR-001', '부산 지점 창고', 'WH-HQ-001', '본사 물류 센터', 'DELIVERED', '2026-04-20 10:00:00', '2026-04-21 14:00:00', '2026-04-22 11:30:00', 'BR003', '홍길동', 'HQ001', '관리자', 535000, '정상 도착 완료', NULL, NULL, NOW(), NOW()),
(DEFAULT, 'SO-2026-0002', 'WH-BR-001', '부산 지점 창고', 'WH-HQ-001', '본사 물류 센터', 'SHIPPED', '2026-05-15 09:30:00', '2026-05-16 13:00:00', NULL, 'BR003', '홍길동', 'HQ001', '관리자', 590000, '도착 확인 대기', NULL, NULL, NOW(), NOW()),
(DEFAULT, 'SO-2026-0003', 'WH-BR-001', '부산 지점 창고', 'WH-HQ-001', '본사 물류 센터', 'APPROVED', '2026-05-22 16:15:00', NULL, NULL, 'BR002', '정민수', 'HQ001', '관리자', 1258000, '정민수 정비사 모바일 등록 출고 대기', NULL, NULL, NOW(), NOW()),
(DEFAULT, 'SO-2026-0004', 'WH-BR-001', '부산 지점 창고', 'WH-HQ-001', '본사 물류 센터', 'REQUESTED', '2026-05-25 11:00:00', NULL, NULL, 'BR003', '홍길동', NULL, NULL, 255000, '본사 검토 대기', NULL, NULL, NOW(), NOW())
ON CONFLICT (so_number) DO UPDATE SET
    status = EXCLUDED.status,
    total_amount = EXCLUDED.total_amount,
    note = EXCLUDED.note,
    updated_at = NOW();


---- 영업 주문 상세 라인(Sales Order Lines) 데이터 삽입
--INSERT INTO sales_order_line (
--    so_number,
--    line_no,
--    sku,
--    name_snapshot,
--    unit_price_snapshot,
--    quantity,
--    fulfilled_quantity,
--    created_at,
--    updated_at
--) VALUES
--('SO-2026-0001', 1, 'OIL-FLT-001', '오일필터', 3200, 50, 50, NOW(), NOW()),
--('SO-2026-0001', 2, 'AIR-FLT-002', '에어필터', 4500, 30, 30, NOW(), NOW()),
--('SO-2026-0001', 3, 'WPR-BLD-24', '와이퍼 블레이드 24인치', 12000, 20, 20, NOW(), NOW()),
--('SO-2026-0002', 1, 'BRK-PAD-RR-001', '브레이크 패드 (후륜)', 35000, 15, 15, NOW(), NOW()),
--('SO-2026-0002', 2, 'BRK-FLU-DOT4-1L', '브레이크 액 DOT4 1L', 6500, 10, 10, NOW(), NOW()),
--('SO-2026-0003', 1, 'BAT-12V-60', '배터리 12V 60Ah', 95000, 10, 0, NOW(), NOW()),
--('SO-2026-0003', 2, 'BRK-PAD-FR-001', '브레이크 패드 (전륜)', 38500, 8, 0, NOW(), NOW()),
--('SO-2026-0004', 1, 'ENG-OIL-5W30-1L', '엔진오일 5W-30 1L', 8500, 30, 0, NOW(), NOW());


-- 영업 주문 상세 라인(Sales Order Lines) 데이터 삽입 (Entity 필수값 반영)
INSERT INTO sales_order_line (
    so_number,
    line_no,
    sku,
    name_snapshot,
    unit_price_snapshot,
    quantity,
    fulfilled_quantity,
    unit_snapshot, -- 필수(Not-Null) 컬럼 추가
    created_at,
    updated_at
) VALUES
('SO-2026-0001', 1, 'OIL-FLT-001', '오일필터', 3200, 50, 50, 'EA', NOW(), NOW()),
('SO-2026-0001', 2, 'AIR-FLT-002', '에어필터', 4500, 30, 30, 'EA', NOW(), NOW()),
('SO-2026-0001', 3, 'WPR-BLD-24', '와이퍼 블레이드 24인치', 12000, 20, 20, 'EA', NOW(), NOW()),
('SO-2026-0002', 1, 'BRK-PAD-RR-001', '브레이크 패드 (후륜)', 35000, 15, 15, 'EA', NOW(), NOW()),
('SO-2026-0002', 2, 'BRK-FLU-DOT4-1L', '브레이크 액 DOT4 1L', 6500, 10, 10, 'EA', NOW(), NOW()),
('SO-2026-0003', 1, 'BAT-12V-60', '배터리 12V 60Ah', 95000, 10, 0, 'EA', NOW(), NOW()),
('SO-2026-0003', 2, 'BRK-PAD-FR-001', '브레이크 패드 (전륜)', 38500, 8, 0, 'EA', NOW(), NOW()),
('SO-2026-0004', 1, 'ENG-OIL-5W30-1L', '엔진오일 5W-30 1L', 8500, 30, 0, 'EA', NOW(), NOW())
ON CONFLICT (so_number, line_no) DO UPDATE SET
    sku = EXCLUDED.sku,
    name_snapshot = EXCLUDED.name_snapshot,
    unit_price_snapshot = EXCLUDED.unit_price_snapshot,
    quantity = EXCLUDED.quantity,
    fulfilled_quantity = EXCLUDED.fulfilled_quantity,
    unit_snapshot = EXCLUDED.unit_snapshot,
    updated_at = NOW();
