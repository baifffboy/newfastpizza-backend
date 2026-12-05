package ru.newfastpizza.tracking.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.tracking.dto.DriverApplicationRequest;
import ru.newfastpizza.tracking.dto.DriverApplicationResponse;
import ru.newfastpizza.tracking.service.DriverApplicationService;

/** Публичная подача заявки водителя. */
@RestController
@RequestMapping("/api/drivers/applications")
@RequiredArgsConstructor
@Tag(name = "Driver registration", description = "Заявка водителя на регистрацию (публично)")
public class DriverApplicationController {

    private final DriverApplicationService applicationService;

    @Operation(summary = "Подать заявку водителя (фамилия, имя, логин, пароль)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DriverApplicationResponse submit(@Valid @RequestBody DriverApplicationRequest request) {
        return applicationService.submit(request);
    }
}
