package com.babynme.app.api.user;

import com.babynme.app.api.user.dto.PasswordChangeRequest;
import com.babynme.app.api.user.dto.UserResponse;
import com.babynme.app.api.user.dto.UserUpdateRequest;
import com.babynme.app.api.user.service.UserService;
import com.babynme.app.config.security.CustomUserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping({"/api/v1/users"})
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal CustomUserPrincipal principal) {
        return userService.getMe(principal.getUserId());
    }

    @PutMapping(value = "/me", consumes = "multipart/form-data")
    public UserResponse updateMe(@AuthenticationPrincipal CustomUserPrincipal principal,
                                 @RequestPart("data") UserUpdateRequest req,
                                 @RequestPart(value = "profile_image", required = false) MultipartFile profileImage) {
        return userService.updateMe(principal.getUserId(), req, profileImage);
    }

    @DeleteMapping("/me")
    public void deleteMe(@AuthenticationPrincipal CustomUserPrincipal principal) {
        userService.softDeleteMe(principal.getUserId());
    }

    @PutMapping("/me/password")
    public void changePassword(@AuthenticationPrincipal CustomUserPrincipal principal,
                               @RequestBody PasswordChangeRequest req) {
        userService.changePassword(principal.getUserId(), req);
    }
}
