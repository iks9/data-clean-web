package com.dataclean.controller;

import com.dataclean.dto.AccountUpdateRequest;
import com.dataclean.dto.AccountRoleUpdateRequest;
import com.dataclean.dto.ApiResponse;
import com.dataclean.dto.AdminUserUpdateRequest;
import com.dataclean.dto.PasswordChangeRequest;
import com.dataclean.service.DataService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/account")
public class AccountController {
    private final DataService dataService;

    public AccountController(DataService dataService) {
        this.dataService = dataService;
    }

    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> currentAccount() {
        return ApiResponse.ok(dataService.currentAccount());
    }

    @GetMapping("/roles")
    public ApiResponse<List<Map<String, Object>>> roles() {
        return ApiResponse.ok(dataService.accountRoles());
    }

    @GetMapping("/users")
    public ApiResponse<List<Map<String, Object>>> users() {
        return ApiResponse.ok(dataService.listAccounts());
    }

    @PutMapping("/me")
    public ApiResponse<Map<String, Object>> updateAccount(@RequestBody AccountUpdateRequest request) {
        return ApiResponse.ok(dataService.updateAccount(request));
    }

    @PutMapping("/password")
    public ApiResponse<Map<String, Object>> changePassword(@RequestBody PasswordChangeRequest request) throws Exception {
        return ApiResponse.ok(dataService.changePassword(request));
    }

    @PutMapping("/users/{id}/role")
    public ApiResponse<Map<String, Object>> updateUserRole(@PathVariable Long id, @RequestBody AccountRoleUpdateRequest request) {
        return ApiResponse.ok(dataService.updateAccountRole(id, request));
    }

    @PutMapping("/users/{id}")
    public ApiResponse<Map<String, Object>> updateUserProfile(@PathVariable Long id, @RequestBody AdminUserUpdateRequest request) {
        return ApiResponse.ok(dataService.updateUserProfile(id, request));
    }
}
