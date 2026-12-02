package com.chatsphere.user;

import com.chatsphere.auth.AuthUserDetails;
import com.chatsphere.common.ApiPaths;
import com.chatsphere.user.dto.UpdateProfileRequest;
import com.chatsphere.user.dto.UserResponse;
import com.chatsphere.user.dto.UserSummary;
import com.chatsphere.user.service.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Authenticated, self-scoped account endpoints. The caller id always comes from the session. */
@RestController
@RequestMapping({ApiPaths.USERS, ApiPaths.USERS_ALIAS})
@Validated
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public UserResponse currentUser(@AuthenticationPrincipal AuthUserDetails principal) {
        return userService.getById(principal.id());
    }

    @PutMapping("/me")
    public UserResponse updateProfile(@AuthenticationPrincipal AuthUserDetails principal,
                                      @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(principal.id(), request);
    }

    @GetMapping("/search")
    public List<UserSummary> search(@AuthenticationPrincipal AuthUserDetails principal,
                                    @RequestParam(name = "q", required = false) String query,
                                    @RequestParam(name = "limit", required = false)
                                    @Min(1) @Max(50) Integer limit) {
        return userService.search(principal.id(), query, limit);
    }
}
