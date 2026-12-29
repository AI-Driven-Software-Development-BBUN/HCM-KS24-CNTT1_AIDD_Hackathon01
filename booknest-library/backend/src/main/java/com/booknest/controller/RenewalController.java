package com.booknest.controller;

import com.booknest.dto.RenewalResult;
import com.booknest.exception.ApiException;
import com.booknest.model.LoanRenewal;
import com.booknest.service.RenewalService;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/loans/{id}")
public class RenewalController {
  private final RenewalService renewalService;

  public RenewalController(RenewalService renewalService) {
    this.renewalService = renewalService;
  }

  @PostMapping("/renew")
  public RenewalResult renewLoan(@PathVariable Long id, @RequestBody(required = false) JsonNode body) {
    return renewalService.renewLoan(id, parseExtraDays(body));
  }

  @GetMapping("/renewals")
  public Map<String, List<LoanRenewal>> listRenewals(@PathVariable Long id) {
    return Map.of("history", renewalService.listRenewals(id));
  }

  /** Reads raw JSON because binding to an Integer field would turn 2.5 into 2 and "3" into 3. */
  private static int parseExtraDays(JsonNode body) {
    JsonNode value = body == null ? null : body.get("extraDays");
    if (value == null || !value.isIntegralNumber() || !value.canConvertToInt()
        || value.intValue() < 1 || value.intValue() > RenewalService.MAX_EXTRA_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST,
          "extraDays must be a whole number from 1 to " + RenewalService.MAX_EXTRA_DAYS);
    }
    return value.intValue();
  }
}
