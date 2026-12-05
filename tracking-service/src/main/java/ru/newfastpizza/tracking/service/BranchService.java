package ru.newfastpizza.tracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.newfastpizza.tracking.model.Branch;
import ru.newfastpizza.tracking.repository.BranchRepository;

/** Данные единственного филиала (точка старта всех доставок). */
@Service
@RequiredArgsConstructor
public class BranchService {

    private final BranchRepository branchRepository;

    /** @return филиал */
    public Branch get() {
        return branchRepository.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new IllegalStateException("В системе не задан филиал (таблица branch пуста)"));
    }
}
