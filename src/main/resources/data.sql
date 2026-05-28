-- 영업 주문/출고 요청서(Sales Orders) 데이터 삽입
INSERT INTO sales_order (
    so_number,
    from_warehouse_code,
    to_warehouse_code,
    status,
    requested_at,
    shipped_at,
    delivered_at,
    requested_by,
    approved_by,
    total_amount,
    note,
    created_at,
    updated_at
) VALUES
('SO-2026-0001', 'WH-BR-001', 'WH-HQ-001', 'DELIVERED', '2026-04-20', '2026-04-21', '2026-04-22', 'BR003', 'HQ001', 535000, '정상 도착 완료', NOW(), NOW()),
('SO-2026-0002', 'WH-BR-001', 'WH-HQ-001', 'SHIPPED', '2026-05-15', '2026-05-16', NULL, 'BR003', 'HQ001', 590000, '도착 확인 대기', NOW(), NOW()),
('SO-2026-0003', 'WH-BR-001', 'WH-HQ-001', 'APPROVED', '2026-05-22', NULL, NULL, 'BR002', 'HQ001', 1258000, '정민수 정비사 모바일 등록 출고 대기', NOW(), NOW()),
('SO-2026-0004', 'WH-BR-001', 'WH-HQ-001', 'REQUESTED', '2026-05-25', NULL, NULL, 'BR003', NULL, 255000, '본사 검토 대기', NOW(), NOW());