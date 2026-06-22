package com.pkm.salesbackend.global.mcp;

/**
 * MCP 도구의 페이징 입력을 서버가 강제 클램프한다(MCP 컨벤션 §5-3, bounded-pagination).
 * <p>Spring AI는 limit/page의 JSON 스키마만 만들고 값은 클램프하지 않으므로, 모델이 보낸 값을
 * 여기서 반드시 좁힌다. limit만 막고 page를 빠뜨리면 큰 page로 깊은 OFFSET 폭주 → DB 풀스캔이 난다.
 */
public final class McpPaging {

    /** 한 번에 가져올 최대 건수. 모델이 더 큰 값을 줘도 100으로 자른다. */
    private static final int MAX_LIMIT = 100;
    private static final int DEFAULT_LIMIT = 20;
    /** page 상한 — OFFSET 폭주 방지(MAX_PAGE=100 → 최대 OFFSET 1만). */
    private static final int MAX_PAGE = 100;

    private McpPaging() {
    }

    /** 모델 입력 limit을 [1, 100]로 클램프(null이면 기본 20). */
    public static int clampLimit(Integer limit) {
        if (limit == null) {
            return DEFAULT_LIMIT;
        }
        return Math.min(Math.max(1, limit), MAX_LIMIT);
    }

    /** 모델 입력 page(0-base)를 [0, MAX_PAGE]로 클램프(null/음수면 0). */
    public static int page(Integer page) {
        if (page == null || page < 0) {
            return 0;
        }
        return Math.min(page, MAX_PAGE);
    }
}
