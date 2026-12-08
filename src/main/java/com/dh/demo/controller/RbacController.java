package com.dh.demo.controller;

import com.dh.demo.config.SecurityUtils;
import com.dh.demo.config.i18n.MessageService;
import com.dh.demo.dto.ModuleDto;
import com.dh.demo.dto.ProfileDto;
import com.dh.demo.dto.UserDto;
import com.dh.demo.dto.request.UpdateEntryAllowedRequest;
import com.dh.demo.dto.response.ApiResponse;
import com.dh.demo.exception.ForbiddenOperationException;
import com.dh.demo.service.IUserService;
import com.dh.demo.service.impl.RbacService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/profiles")
@RequiredArgsConstructor
public class RbacController {

    private final RbacService rbacService;
    private final MessageService messageService;
    private final IUserService userService;

    /**
     * Menu del usuario: cualquier usuario logueado lo pide al iniciar sesion, pero
     * un no-administrador solo puede leer los modulos de SU perfil (403/1018 si no).
     */
    @GetMapping("/{profileId}/modules")
    public ResponseEntity<List<ModuleDto>> getModulesWithActions(
            @PathVariable Long profileId,
            Authentication authentication) {

        if (!SecurityUtils.isAdmin(authentication)) {

            Long ownProfileId = userService.findByEmail(authentication.getName())
                    .map(UserDto::getProfile)
                    .map(ProfileDto::getProId)
                    .orElse(null);

            if (!profileId.equals(ownProfileId)) {
                throw new ForbiddenOperationException(messageService.getMessage("security.forbidden"));
            }
        }

        return ResponseEntity.ok(rbacService.getModulesWithActionsByProfile(profileId));
    }

    @PatchMapping("/{profileId}/modules/{moduleId}/entry-allowed")
    public ResponseEntity<ApiResponse<Void>> updateEntryAllowed(
            @PathVariable Long profileId,
            @PathVariable Long moduleId,
            @Valid @RequestBody UpdateEntryAllowedRequest request) {

        rbacService.updateEntryAllowed(profileId, moduleId, request.getEntryAllowed());

        ApiResponse<Void> response = ApiResponse.success(
                messageService.getMessage("permission.entryAllowed.updated"),
                null
        );

        return ResponseEntity.ok(response);
    }
}