package cn.campuscircle;

import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

// The classroom profile has five simulated accounts. No session endpoint in other profiles.
@Profile("demo")
@RestController
class DemoAccess {
    private final Map<Integer, String> tokens = new HashMap<>();

    DemoAccess() {
        for (int i = 1; i <= 5; i++) tokens.put(i, UUID.randomUUID().toString());
    }

    @PostMapping(value = "/demo/session/{account}", headers = "X-Classroom=local")
    Map<String, String> session(@PathVariable int account) {
        if (!tokens.containsKey(account)) throw Problem.invalid();
        return Map.of("token", tokens.get(account));
    }

    int actor(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        for (var session : tokens.entrySet()) {
            if (("Bearer " + session.getValue()).equals(auth)) return session.getKey();
        }
        throw new Problem(401, "UNAUTHENTICATED", "请先选择演示身份");
    }
}
