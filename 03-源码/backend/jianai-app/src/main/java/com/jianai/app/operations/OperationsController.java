package com.jianai.app.operations;

import com.jianai.common.exception.BizException;
import com.jianai.common.exception.ErrorCode;
import com.jianai.common.result.Result;
import com.jianai.common.security.CurrentUserHolder;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/operations")
@RequiredArgsConstructor
public class OperationsController {
    private final NoticeService notices;
    private final ClosureService closures;
    private final CashDeskService cashDesk;
    private final JdbcTemplate jdbc;

    @GetMapping("/notices")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Result<NoticeService.Inbox> notices(@RequestParam(defaultValue="9223372036854775807") long before) {
        return Result.ok(notices.list(CurrentUserHolder.getOrAnonymous().memberId(),before));
    }

    @GetMapping("/notices/unread")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Result<Integer> unread() { return Result.ok(notices.unread(CurrentUserHolder.getOrAnonymous().memberId())); }

    @PostMapping("/notices/{id}/read")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Result<Void> read(@PathVariable long id) {
        notices.read(CurrentUserHolder.getOrAnonymous().memberId(),id);
        return Result.ok();
    }

    @GetMapping("/stores")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public Result<List<StoreChoice>> stores() {
        var user=CurrentUserHolder.getOrAnonymous();
        return Result.ok(jdbc.query("SELECT id,name FROM t_st_store WHERE deleted=0 AND (? OR id=?) ORDER BY id",
                (r,n)->new StoreChoice(r.getLong(1),r.getString(2)),user.isAdmin(),user.storeId()));
    }

    @GetMapping("/closures")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public Result<List<ClosureService.Closure>> closures(@RequestParam long storeId) {
        scope(storeId);
        return Result.ok(closures.list(storeId));
    }

    @PostMapping("/closures/preview")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public Result<List<ClosureService.Impact>> preview(@Valid @RequestBody ClosureService.Request request) {
        scope(request.storeId());
        return Result.ok(closures.preview(request));
    }

    @GetMapping("/closures/{id}/impact")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public Result<List<ClosureService.Impact>> impact(@RequestParam long storeId,@PathVariable long id) {
        scope(storeId);
        return Result.ok(closures.remaining(storeId,id));
    }

    @PostMapping("/closures")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public Result<ClosureService.Applied> add(@Valid @RequestBody ClosureService.Request request) {
        scope(request.storeId());
        return Result.ok(closures.apply(request,CurrentUserHolder.getOrAnonymous().userId()));
    }

    @PostMapping("/closures/{id}/revoke")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public Result<Void> revoke(@RequestParam long storeId,@PathVariable long id) {
        scope(storeId);
        closures.revoke(storeId,id);
        return Result.ok();
    }

    @GetMapping("/shifts")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public Result<List<CashDeskService.Close>> shifts(@RequestParam long storeId) {
        scope(storeId);
        return Result.ok(cashDesk.history(storeId));
    }

    @GetMapping("/shifts/preview")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public Result<CashDeskService.Preview> shiftPreview(@RequestParam long storeId,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime end) {
        scope(storeId);
        return Result.ok(cashDesk.preview(storeId,start,end));
    }

    @PostMapping("/shifts")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public Result<CashDeskService.Close> close(@RequestParam long storeId,@Valid @RequestBody CashDeskService.CloseRequest request) {
        scope(storeId);
        return Result.ok(cashDesk.close(storeId,request,CurrentUserHolder.getOrAnonymous().userId()));
    }

    @GetMapping("/shifts/export")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ResponseEntity<String> export(@RequestParam long storeId,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime end) {
        scope(storeId);
        var csv = new StringBuilder("\uFEFF支付单号,付款方式,交易,金额,经手账号ID,发生时间\r\n");
        for (var entry : cashDesk.entries(storeId,start,end)) {
            String number = entry.paymentNo().replace("\"", "\"\"");
            if (!number.isEmpty() && "=+-@\t\r\n".indexOf(number.charAt(0))>=0) number="'"+number;
            csv.append('"').append(number).append("\",").append(entry.payType()).append(',')
                    .append(entry.action()==1?"收款":"退款").append(',').append(entry.amount().toPlainString())
                    .append(',').append(entry.handledBy()==null?"":entry.handledBy()).append(',')
                    .append(entry.occurredAt()).append("\r\n");
        }
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=jianai-shift.csv")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8")).body(csv.toString());
    }

    private void scope(long storeId) {
        var user=CurrentUserHolder.getOrAnonymous();
        if (!user.isAdmin() && !java.util.Objects.equals(user.storeId(),storeId))
            throw new BizException(ErrorCode.AUTH_STORE_SCOPE_DENIED);
        if (jdbc.queryForObject("SELECT COUNT(*) FROM t_st_store WHERE id=? AND deleted=0",Integer.class,storeId)==0)
            throw new BizException(ErrorCode.STORE_NOT_FOUND);
    }

    public record StoreChoice(long id,String name) {}
}
