package cat.salaq.booking.scheduling.infrastructure.web;

import cat.salaq.booking.scheduling.application.ListProposalsService;
import cat.salaq.booking.scheduling.application.ResolveProposalService;
import cat.salaq.booking.scheduling.domain.SessionId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What instructors proposed, waiting for an administrator. Admin-only in the security configuration. */
@RestController
@RequestMapping("/api/admin/proposals")
class AdminProposalController {

    record RejectRequest(@NotBlank @Size(max = 500) String reason) {}

    private final ListProposalsService list;
    private final ResolveProposalService resolve;

    AdminProposalController(ListProposalsService list, ResolveProposalService resolve) {
        this.list = list;
        this.resolve = resolve;
    }

    @GetMapping
    List<ProposalResponse> pending() {
        return list.pending().stream().map(ProposalResponse::from).toList();
    }

    /** Confirms the session and, when it belongs to a series, the whole series. */
    @PostMapping("/{id}/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirm(@PathVariable UUID id) {
        resolve.confirm(new SessionId(id));
    }

    @PostMapping("/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reject(@PathVariable UUID id, @Valid @RequestBody RejectRequest request) {
        resolve.reject(new SessionId(id), request.reason());
    }
}
