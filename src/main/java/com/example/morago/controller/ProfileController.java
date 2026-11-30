package com.example.morago.controller;

import com.example.morago.model.dto.requests.PageRequest;
import com.example.morago.model.dto.requests.call.CallHistoryRequest;
import com.example.morago.model.dto.requests.category.CategoryPageRequest;
import com.example.morago.model.dto.requests.notification.NotificationGetCountRequest;
import com.example.morago.model.dto.requests.user.UpdatePasswordRequest;
import com.example.morago.model.dto.response.LanguageResponse;
import com.example.morago.model.dto.response.PageResponse;
import com.example.morago.model.dto.response.calls.CallsGetHistoryResponse;
import com.example.morago.model.dto.response.theme.ThemeResponse;
import com.example.morago.model.dto.response.theme.UserThemesResponse;
import com.example.morago.model.entity.Category;
import com.example.morago.model.entity.File;
import com.example.morago.model.entity.Notification;
import com.example.morago.service.*;
import com.example.morago.service.file.FileService;
import com.example.morago.service.notification.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("profile")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "ProfileController", description = "Access: [TRANSLATOR, USER]")
public class ProfileController {
    private final FileService fileService;
    private final UserService userService;
    private final CategoryService categoryService;
    private final CallService callService;
    private final NotificationService notificationService;
    private final ThemeService themeService;
    private final LanguageService languageService;

    @GetMapping("/balance")
    @Operation(description = "Get current user balance")
    public ResponseEntity<Integer> getBalance(Authentication authentication) {
        Long userId = userService.extractUserId(authentication);
        return ResponseEntity.ok(userService.getBalance(userId));
    }

    @GetMapping("/calls/history")
    @Operation(description = "Get current user call history")
    public ResponseEntity<Page<CallsGetHistoryResponse>> getCallHistory(Authentication authentication, @ParameterObject CallHistoryRequest req) {
        Long userId = userService.extractUserId(authentication);
        Pageable pageable = req.toPageable();
        return ResponseEntity.ok(callService.getCallHistory(userId, pageable));
    }

    @GetMapping("/notifications")
    @Operation(description = "Get current user notifications")
    public ResponseEntity<Page<Notification>> getNotifications(
            Authentication authentication,
            PageRequest req
    ) {
        Long userId = userService.extractUserId(authentication);

        return ResponseEntity.ok(notificationService.getAllUserNotifications(userId, req.toPageable()));
    }

    @GetMapping("/notifications/count")
    @Operation(description = "Get current user notifications")
    public ResponseEntity<Integer> getNotificationsCount(
            Authentication authentication,
            NotificationGetCountRequest req
    ) {
        Long userId = userService.extractUserId(authentication);

        return ResponseEntity.ok(notificationService.getCount(userId, req));
    }

    @PostMapping("/notifications/clear")
    @Operation(description = "Clear all current user notifications")
    public ResponseEntity<Void> clearNotifications(Authentication authentication) {
        Long userId = userService.extractUserId(authentication);
        notificationService.clearAllUserNotifications(userId);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password/update")
    @Operation(description = "Update password")
    public void updatePassword(Authentication authentication, @RequestBody UpdatePasswordRequest request) {
        Long userId = userService.extractUserId(authentication);
        userService.updatePassword(userId, request);
    }

    @Operation(description = "Upload avatar image", requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
            content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE)))
    @PostMapping(value = "/avatar/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public File uploadAvatar(
            @Parameter(description = "Avatar file", content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE))
            @RequestParam("file") MultipartFile file,
            Authentication authentication
    ) {
        Long userId = userService.extractUserId(authentication);
        return fileService.replaceUserAvatar(userId, file);
    }

    @DeleteMapping("/avatar/delete")
    @Operation(description = "Delete avatar image")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAvatar(Authentication authentication) {
        Long userId = userService.extractUserId(authentication);
        fileService.deleteUserAvatar(userId);
    }

    /** Themes  and Categories*/

    @GetMapping("/categories")
    @Operation(description = "Get public list of categories")
    public Page<Category> getAllCategories(@ModelAttribute CategoryPageRequest categoryPageRequest) {
        return categoryService.getPublicCategories(categoryPageRequest);
    }

    @GetMapping("/categories/{categoryId}/themes")
    @Operation(description = "Get themes by category")

    public PageResponse<ThemeResponse> getThemesByCategory(
            @PathVariable Long categoryId, @ModelAttribute CategoryPageRequest categoryPageRequest
    ) {
        return themeService.getThemesByCategoryId(categoryId, categoryPageRequest);
    }

    @GetMapping("/themes/popular")
    @Operation(description = "Get popular themes")
    public PageResponse<ThemeResponse> getPopularThemes(@ModelAttribute PageRequest pageRequest) {
        return themeService.getPopularThemes(pageRequest);
    }

    @GetMapping("/themes/recent-calls")
    public PageResponse<ThemeResponse> getThemesByRecentCalls(@ModelAttribute PageRequest pageRequest, Authentication authentication) {
        Long userId = userService.extractUserId(authentication);
        return themeService.getLastCalledTheme(userId, pageRequest);
    }

    @GetMapping("/themes")
    @Operation(description = "Get current user favorite themes")
    public ResponseEntity<UserThemesResponse> getThemes(Authentication authentication) {
        Long userId = userService.extractUserId(authentication);
        UserThemesResponse themes = themeService.getUserThemes(userId);
        return ResponseEntity.ok(themes);
    }

    @PostMapping("/themes/{id}/favorite")
    @Operation(description = "Add theme to favorites")
    public ResponseEntity<Void> addFavoriteTheme(@PathVariable Long id, Authentication authentication) {
        Long userId = userService.extractUserId(authentication);
        themeService.addFavoriteTheme(userId, id);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/themes/{id}/favorite")
    @Operation(description = "Remove theme from favorites")
    public ResponseEntity<Void> removeFavoriteTheme(@PathVariable Long id, Authentication authentication) {
        Long userId = userService.extractUserId(authentication);
        themeService.removeFavoriteTheme(userId, id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/languages")
    public List<LanguageResponse> getAllLanguages() {
        return languageService.getAllActive();
    }
}
