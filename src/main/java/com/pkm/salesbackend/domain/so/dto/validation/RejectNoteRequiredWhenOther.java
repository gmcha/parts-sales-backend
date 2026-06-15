package com.pkm.salesbackend.domain.so.dto.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

/**
 * 발주 거절 요청의 교차 필드 제약: rejectCause가 OTHER(기타)이면 rejectNote가 필수다.
 *
 * <p>타입(클래스)레벨 제약이라 위반은 특정 필드가 아닌 루트 빈에 걸린다(ObjectError).
 * GlobalExceptionHandler는 ObjectError를 "필드명 없이 메시지만"으로 직렬화하므로,
 * 내부 바인딩명(예: getter 파생 property)을 노출하지 않으려면 메시지를 self-describing하게 둔다.
 */
@Documented
@Constraint(validatedBy = RejectNoteRequiredWhenOtherValidator.class)
@Target(TYPE)
@Retention(RUNTIME)
public @interface RejectNoteRequiredWhenOther {
    String message() default "거절 사유가 OTHER(기타)인 경우 rejectNote는 필수입니다.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
