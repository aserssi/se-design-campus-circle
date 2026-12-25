package cn.campuscircle;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

class Problem extends RuntimeException {
    final int status;
    final String code;

    Problem(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    static Problem invalid() {
        return new Problem(400, "INVALID_REQUEST", "请检查必填信息、目标人数和截止时间");
    }

    static Problem forbidden() {
        return new Problem(403, "FORBIDDEN", "当前身份无权操作");
    }

    static Problem missing() {
        return new Problem(404, "NOT_FOUND", "未找到该记录");
    }
}

@RestControllerAdvice
class Errors {
    @ExceptionHandler(Problem.class)
    ResponseEntity<Map<String, String>> response(Problem p) {
        return ResponseEntity.status(p.status).body(Map.of(
            "code", p.code, "message", p.getMessage(), "traceId", UUID.randomUUID().toString()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<Map<String, String>> invalid() {
        return response(Problem.invalid());
    }

    @ExceptionHandler(org.springframework.dao.DataAccessException.class)
    ResponseEntity<Map<String, String>> databaseError() {
        return response(new Problem(500, "INTERNAL_ERROR", "数据库操作失败，请稍后重试"));
    }
}
