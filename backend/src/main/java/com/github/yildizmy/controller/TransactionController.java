package com.github.yildizmy.controller;

import com.github.yildizmy.dto.response.TransactionResponse;
import com.github.yildizmy.security.UserDetailsImpl;
import com.github.yildizmy.service.TransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    /**
     * Fetches a single transaction by the given id.
     *
     * @param id
     * @return TransactionResponse wrapped by ResponseEntity<T>
     */
    @PreAuthorize("hasRole(T(com.github.yildizmy.domain.enums.RoleType).ROLE_USER)")
    @GetMapping("/{id}")
    public ResponseEntity<TransactionResponse> findById(@PathVariable long id) {
        final TransactionResponse response = transactionService.findById(id);
        return ResponseEntity.ok(response);
    }

    /**
     * Fetches a single transaction by the given referenceNumber.
     *
     * @param referenceNumber
     * @return TransactionResponse wrapped by ResponseEntity<T>
     */
    @PreAuthorize("hasRole(T(com.github.yildizmy.domain.enums.RoleType).ROLE_USER)")
    @GetMapping("/references/{referenceNumber}")
    public ResponseEntity<TransactionResponse> findByReferenceNumber(@PathVariable UUID referenceNumber) {
        final TransactionResponse response = transactionService.findByReferenceNumber(referenceNumber);
        return ResponseEntity.ok(response);
    }

    /**
     * Fetches all transaction by the given userId.
     *
     * @param userId
     * @return List of TransactionResponse wrapped by ResponseEntity<T>
     */
    @PreAuthorize("hasRole(T(com.github.yildizmy.domain.enums.RoleType).ROLE_USER)")
    @GetMapping("/users/{userId}")
    public ResponseEntity<Page<TransactionResponse>> findAllByUserId(@PathVariable long userId) {
        final Page<TransactionResponse> response = new PageImpl<>(transactionService.findAllByUserId(userId));
        return ResponseEntity.ok(response);
    }

    /**
     * Fetches all transactions based on the given paging and sorting parameters.
     *
     * @param pageable
     * @return List of TransactionResponse wrapped by ResponseEntity<T>
     */
    @PreAuthorize("hasRole(T(com.github.yildizmy.domain.enums.RoleType).ROLE_USER)")
    @GetMapping
    public ResponseEntity<Page<TransactionResponse>> findAll(Pageable pageable) {
        final Page<TransactionResponse> response = transactionService.findAll(pageable);
        return ResponseEntity.ok(response);
    }

    /**
     * Exports transactions for the current user within the specified date range as CSV.
     *
     * @param startDate start date in format dd.MM.yyyy
     * @param endDate end date in format dd.MM.yyyy
     * @return CSV file containing transaction records
     */
    @PreAuthorize("hasRole(T(com.github.yildizmy.domain.enums.RoleType).ROLE_USER)")
    @GetMapping("/export")
    public ResponseEntity<String> exportTransactions(
            @RequestParam String startDate,
            @RequestParam String endDate) {

        final UserDetailsImpl userDetails = (UserDetailsImpl) SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal();
        final Long userId = userDetails.getId();

        final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        final LocalDate start = LocalDate.parse(startDate, formatter);
        final LocalDate end = LocalDate.parse(endDate, formatter);

        final List<TransactionResponse> transactions = transactionService.findAllByUserIdAndDateRange(userId, start, end);

        final String csvContent = generateCsv(transactions);

        final HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentDispositionFormData("attachment", "transactions.csv");

        return ResponseEntity.ok()
                .headers(headers)
                .body(csvContent);
    }

    /**
     * Generates CSV content from transaction list.
     *
     * @param transactions list of transactions
     * @return CSV formatted string
     */
    private String generateCsv(List<TransactionResponse> transactions) {
        final StringBuilder sb = new StringBuilder();

        sb.append("交易ID,发送方名称,接收方名称,金额,币种,交易类型,创建时间\n");

        for (TransactionResponse t : transactions) {
            sb.append(t.getId()).append(",");

            final String senderName = t.getFromWallet() != null && t.getFromWallet().getUser() != null
                    ? escapeCsvField(t.getFromWallet().getUser().getFirstName() + " " + t.getFromWallet().getUser().getLastName())
                    : "";
            sb.append(senderName).append(",");

            final String receiverName = t.getToWallet() != null && t.getToWallet().getUser() != null
                    ? escapeCsvField(t.getToWallet().getUser().getFirstName() + " " + t.getToWallet().getUser().getLastName())
                    : "";
            sb.append(receiverName).append(",");

            sb.append(t.getAmount()).append(",");
            sb.append("USD,");

            final String typeName = t.getType() != null ? escapeCsvField(t.getType().getName()) : "";
            sb.append(typeName).append(",");

            sb.append(t.getCreatedAt()).append("\n");
        }

        return sb.toString();
    }

    /**
     * Escapes CSV field if it contains special characters (comma, quote, newline).
     *
     * @param field the field to escape
     * @return escaped field
     */
    private String escapeCsvField(String field) {
        if (field == null) {
            return "";
        }
        if (field.contains(",") || field.contains("\"") || field.contains("\n") || field.contains("\r")) {
            return "\"" + field.replace("\"", "\"\"") + "\"";
        }
        return field;
    }
}
