package ru.newfastpizza.tracking.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import ru.newfastpizza.common.contract.InternalCreateUserRequest;
import ru.newfastpizza.common.contract.InternalUserResponse;

import java.util.UUID;

/** Клиент auth-service: учётные записи водителей. */
@FeignClient(name = "auth-service", url = "${app.clients.auth-service.url}")
public interface AuthClient {

    @PostMapping("/internal/users")
    InternalUserResponse createUser(@RequestBody InternalCreateUserRequest request);

    @PostMapping("/internal/users/{id}/block")
    InternalUserResponse block(@PathVariable("id") UUID id);

    @PostMapping("/internal/users/{id}/unblock")
    InternalUserResponse unblock(@PathVariable("id") UUID id);
}
