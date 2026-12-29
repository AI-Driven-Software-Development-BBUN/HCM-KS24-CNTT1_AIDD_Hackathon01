package com.booknest.controller;

import com.booknest.exception.ApiException;
import com.booknest.model.Loan;
import com.booknest.model.ReturnCondition;
import com.booknest.service.ReturnService;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/loans/{id}")
public class ReturnController {
  private final ReturnService returnService;

  public ReturnController(ReturnService returnService) {
    this.returnService = returnService;
  }

  @PostMapping("/return")
  public Map<String, Loan> returnLoan(@PathVariable Long id, @RequestBody(required = false) JsonNode body) {
    return Map.of("loan", returnService.returnLoan(id, parseCondition(body)));
  }

  /** The condition is optional, so only a missing body, a missing field or null means GOOD. */
  private static ReturnCondition parseCondition(JsonNode body) {
    if (body == null) {
      return ReturnCondition.GOOD;
    }
    if (!body.isObject()) {
      throw invalidCondition();
    }
    if (!body.hasNonNull("condition")) {
      return ReturnCondition.GOOD;
    }
    JsonNode value = body.get("condition");
    for (ReturnCondition condition : ReturnCondition.values()) {
      if (value.isTextual() && condition.name().equals(value.textValue())) {
        return condition;
      }
    }
    throw invalidCondition();
  }

  private static ApiException invalidCondition() {
    return new ApiException(HttpStatus.BAD_REQUEST, "condition must be GOOD or MINOR_DAMAGE");
  }
}
