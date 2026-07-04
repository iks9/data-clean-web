package com.dataclean.controller;

import com.dataclean.dto.ApiResponse;
import com.dataclean.dto.LoginRequest;
import com.dataclean.service.DataService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final DataService dataService;

    public AuthController(DataService dataService) {
        this.dataService = dataService;
    }

    @PostMapping("/login")
    public ApiResponse<Map<String, Object>> login(@RequestBody LoginRequest request) throws Exception {
        return ApiResponse.ok(dataService.login(request.getUsername(), request.getPassword()));
    }

    @PostMapping("/register")
    public ApiResponse<Map<String, Object>> register(@RequestBody LoginRequest request) throws Exception {
        return ApiResponse.ok(dataService.register(request));
    }
}
