-- =====================
-- sales_order 채번 시퀀스
-- =====================
-- soNumber 채번용 시퀀스. nextval이 원자적이라 동시 생성에도 유일 번호를 보장한다(Procurement PO와 동일 방식).
-- 아래 시드가 SO-2026-0001~0004를 차지하므로 5부터 시작해 so_number(UNIQUE) 충돌을 피한다.
CREATE SEQUENCE IF NOT EXISTS sales_order_no_seq START WITH 5 INCREMENT BY 1;

-- =====================
-- sales_order
-- =====================
INSERT INTO sales_order (so_number, version, from_warehouse_code, from_warehouse_name, to_warehouse_code, to_warehouse_name,
                         status,
                         draft_at, draft_by, draft_name,
                         requested_at, requested_by, requested_name,
                         canceled_at, canceled_by, canceled_name,
                         approved_at, approved_by, approved_name,
                         rejected_at, rejected_by, rejected_name,
                         shipped_at,
                         received_at, received_by, received_name,
                         total_amount, note, reject_cause, reject_note,
                         created_at, updated_at)
VALUES
    ('SO-2026-0001', 0, 'WH-BR-001', '강남 1지점', 'WH-HQ-001', '본사 중앙창고',
     'DELIVERED',
     '2026-04-19', 'BR002', '정민수',
     '2026-04-20', 'BR001', '이상철',
     NULL, NULL, NULL,
     '2026-04-20', 'HQ001', '김영희',
     NULL, NULL, NULL,
     '2026-04-21',
     '2026-04-22', 'BR002', '정민수',
     535000, '정상 도착 완료', NULL, NULL,
     '2026-04-19', '2026-04-22'),

    ('SO-2026-0002', 0, 'WH-BR-001', '강남 1지점', 'WH-HQ-001', '본사 중앙창고',
     'SHIPPED',
     '2026-05-14', 'BR002', '정민수',
     '2026-05-15', 'BR001', '이상철',
     NULL, NULL, NULL,
     '2026-05-15', 'HQ001', '김영희',
     NULL, NULL, NULL,
     '2026-05-16',
     NULL, NULL, NULL,
     590000, '도착 확인 대기', NULL, NULL,
     '2026-05-14', '2026-05-16'),

    ('SO-2026-0003', 0, 'WH-BR-001', '강남 1지점', 'WH-HQ-001', '본사 중앙창고',
     'SHIPPED',
     '2026-05-21', 'BR002', '정민수',
     '2026-05-22', 'BR001', '이상철',
     NULL, NULL, NULL,
     '2026-05-23', 'HQ001', '김영희',
     NULL, NULL, NULL,
     '2026-05-23',
     NULL, NULL, NULL,
     1258000, '정민수 정비사 모바일 등록 출고 완료', NULL, NULL,
     '2026-05-21', '2026-05-23'),

    ('SO-2026-0004', 0, 'WH-BR-001', '강남 1지점', 'WH-HQ-001', '본사 중앙창고',
     'REQUESTED',
     '2026-05-24', 'BR002', '정민수',
     '2026-05-25', 'BR001', '이상철',
     NULL, NULL, NULL,
     NULL, NULL, NULL,
     NULL, NULL, NULL,
     NULL,
     NULL, NULL, NULL,
     255000, '본사 검토 대기', NULL, NULL,
     '2026-05-24', '2026-05-25')

ON CONFLICT (so_number) DO NOTHING;

-- =====================
-- sales_order_line
-- =====================
-- sales_order_id는 so_number로 헤더를 찾아 채운다(IDENTITY로 자동 생성된 PK에 의존하지 않아 안전).
INSERT INTO sales_order_line (sales_order_id, line_no, sku, name_snapshot, unit_price_snapshot, unit_snapshot,
                               quantity, fulfilled_quantity, line_amount, created_at, updated_at)
VALUES
    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0001'), 1, 'OIL-FLT-001',      '오일필터',              3200, NULL, 50, 50,  160000, NOW(), NOW()),
    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0001'), 2, 'AIR-FLT-002',      '에어필터',              4500, NULL, 30, 30,  135000, NOW(), NOW()),
    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0001'), 3, 'WPR-BLD-24',       '와이퍼 블레이드 24인치', 12000, NULL, 20, 20,  240000, NOW(), NOW()),

    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0002'), 1, 'BRK-PAD-RR-001',   '브레이크 패드 (후륜)',   35000, NULL, 15,  0,  525000, NOW(), NOW()),
    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0002'), 2, 'BRK-FLU-DOT4-1L',  '브레이크 액 DOT4 1L',    6500, NULL, 10,  0,   65000, NOW(), NOW()),

    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0003'), 1, 'BAT-12V-60',       '배터리 12V 60Ah',       95000, NULL, 10,  0,  950000, NOW(), NOW()),
    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0003'), 2, 'BRK-PAD-FR-001',   '브레이크 패드 (전륜)',   38500, NULL,  8,  0,  308000, NOW(), NOW()),

    ((SELECT id FROM sales_order WHERE so_number = 'SO-2026-0004'), 1, 'ENG-OIL-5W30-1L',  '엔진오일 5W-30 1L',      8500, NULL, 30,  0,  255000, NOW(), NOW())

ON CONFLICT (sales_order_id, line_no) DO NOTHING;
