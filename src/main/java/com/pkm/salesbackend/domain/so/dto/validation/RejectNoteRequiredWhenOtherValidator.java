package com.pkm.salesbackend.domain.so.dto.validation;

import com.pkm.salesbackend.domain.so.dto.request.SalesOrderRejectRequest;
import com.pkm.salesbackend.domain.so.entity.RejectCause;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class RejectNoteRequiredWhenOtherValidator
        implements ConstraintValidator<RejectNoteRequiredWhenOther, SalesOrderRejectRequest> {

    @Override
    public boolean isValid(SalesOrderRejectRequest request, ConstraintValidatorContext context) {
        // rejectCause null은 @NotNull이 따로 잡는다. 여기선 OTHER일 때 rejectNote 존재만 검증.
        if (request == null || request.rejectCause() != RejectCause.OTHER) {
            return true;
        }
        String note = request.rejectNote();
        // 위반은 기본 동작(루트 빈 = ObjectError)으로 둔다 — addPropertyNode를 호출하면
        // FieldError로 분류돼 detail에 내부 바인딩명이 노출되므로 사용하지 않는다.
        return note != null && !note.isBlank();
    }
}
