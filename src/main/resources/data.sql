-- =====================
-- sales_order
-- =====================
INSERT INTO sales_order (so_number, from_warehouse_code, from_warehouse_name, to_warehouse_code, to_warehouse_name,
                         status, requested_at, shipped_at, delivered_at,
                         requested_by, requested_name, approved_by, approved_name,
                         total_amount, note, reject_cause, reject_note,
                         created_at, updated_at)
VALUES
    ('SO-2026-0001', 'WH-BR-001', NULL, 'WH-HQ-001', NULL,
     'DELIVERED', '2026-04-20', '2026-04-21', '2026-04-22',
     'BR003', NULL, 'HQ001', NULL,
     535000, '정상 도착 완료', NULL, NULL,
     NOW(), NOW()),

    ('SO-2026-0002', 'WH-BR-001', NULL, 'WH-HQ-001', NULL,
     'SHIPPED', '2026-05-15', '2026-05-16', NULL,
     'BR003', NULL, 'HQ001', NULL,
     590000, '도착 확인 대기', NULL, NULL,
     NOW(), NOW()),

    ('SO-2026-0003', 'WH-BR-001', NULL, 'WH-HQ-001', NULL,
     'APPROVED', '2026-05-22', NULL, NULL,
     'BR002', NULL, 'HQ001', NULL,
     1258000, '정민수 정비사 모바일 등록 출고 대기', NULL, NULL,
     NOW(), NOW()),

    ('SO-2026-0004', 'WH-BR-001', NULL, 'WH-HQ-001', NULL,
     'REQUESTED', '2026-05-25', NULL, NULL,
     'BR003', NULL, NULL, NULL,
     255000, '본사 검토 대기', NULL, NULL,
     NOW(), NOW())

ON CONFLICT (so_number) DO NOTHING;

-- =====================
-- sales_order_line
-- =====================
-- sales_order_id는 so_number로 헤더를 찾아 채운다(IDENTITY로 자동 생성된 PK에 의존하지 않아 안전).
INSERT INTO sales_order_line (sales_order_id, line_no, sku, name_snapshot, unit_price_snapshot, unit_snapshot,
                               quantity, fulfilled_quantity, created_at, updated_at)
VALUES
    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0001'), 1, 'OIL-FLT-001',      '오일필터',              3200, NULL, 50, 50, NOW(), NOW()),
    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0001'), 2, 'AIR-FLT-002',      '에어필터',              4500, NULL, 30, 30, NOW(), NOW()),
    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0001'), 3, 'WPR-BLD-24',       '와이퍼 블레이드 24인치', 12000, NULL, 20, 20, NOW(), NOW()),

    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0002'), 1, 'BRK-PAD-RR-001',   '브레이크 패드 (후륜)',   35000, NULL, 15, 15, NOW(), NOW()),
    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0002'), 2, 'BRK-FLU-DOT4-1L',  '브레이크 액 DOT4 1L',    6500, NULL, 10, 10, NOW(), NOW()),

    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0003'), 1, 'BAT-12V-60',       '배터리 12V 60Ah',       95000, NULL, 10,  0, NOW(), NOW()),
    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0003'), 2, 'BRK-PAD-FR-001',   '브레이크 패드 (전륜)',   38500, NULL,  8,  0, NOW(), NOW()),

    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0004'), 1, 'ENG-OIL-5W30-1L',  '엔진오일 5W-30 1L',      8500, NULL, 30,  0, NOW(), NOW())

ON CONFLICT (sales_order_id, line_no) DO NOTHING;
