package cn.campuscircle;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("demo")
@RequestMapping("/api/v1")
class RecruitmentApi {
    record Post(String category, String title, String description, String campus,
                Integer capacity, Instant deadline, Boolean shareContact) {}
    record Application(String note, Boolean shareContact) {}
    record Card(long id, String ownerNickname, String category, String title, String description,
                String campus, int capacity, Instant deadline, String status, int memberCount,
                int remaining, String endReason, Instant endedAt) {}
    record Entry(long applicationId, long recruitmentId, String applicantNickname,
                 String status, String note, Instant createdAt, Instant decidedAt) {}

    private final DemoAccess access;
    private final RecruitmentService service;

    RecruitmentApi(DemoAccess access, RecruitmentService service) {
        this.access = access;
        this.service = service;
    }

    @PostMapping("/recruitments")
    @ResponseStatus(HttpStatus.CREATED)
    Card publish(HttpServletRequest request, @RequestBody Post form) {
        return service.publish(access.actor(request), form);
    }

    @GetMapping("/recruitments")
    List<Card> search(HttpServletRequest request, @RequestParam(required=false) String campus,
                      @RequestParam(required=false) String category,
                      @RequestParam(defaultValue="true") boolean onlyOpen) {
        access.actor(request);
        return service.search(campus, category, onlyOpen);
    }

    @GetMapping("/recruitments/{id}")
    Card detail(HttpServletRequest request, @PathVariable long id) {
        access.actor(request);
        return service.detail(id);
    }

    @PostMapping("/recruitments/{id}/applications")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> apply(HttpServletRequest request, @PathVariable long id, @RequestBody Application form) {
        return service.apply(access.actor(request), id, form);
    }

    @GetMapping("/recruitments/{id}/applications")
    List<Entry> queue(HttpServletRequest request, @PathVariable long id,
                      @RequestParam(required=false) String status) {
        return service.queue(access.actor(request), id, status);
    }

    @GetMapping("/me/applications")
    List<Entry> mine(HttpServletRequest request) {
        return service.mine(access.actor(request));
    }

    @PostMapping("/recruitments/{id}/applications/{applicationId}/approval")
    Map<String, Object> approve(HttpServletRequest request, @PathVariable long id,
                                @PathVariable long applicationId) {
        return service.approve(access.actor(request), id, applicationId);
    }
}
