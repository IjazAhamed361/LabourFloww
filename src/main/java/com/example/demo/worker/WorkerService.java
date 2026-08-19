package com.example.demo.worker;

import com.example.demo.attendance.ActiveWorkerCache;
import com.example.demo.exception.WorkerNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class WorkerService {

    private final WorkerRepository workerRepository;
    private final ActiveWorkerCache activeWorkerCache;

    public List<Worker> getAllWorkers() {
        return workerRepository.findAll();
    }

    public Worker getWorker(Long id) {
        return workerRepository.findById(id)
                .orElseThrow(() -> new WorkerNotFoundException(id));
    }

    @Transactional
    public Worker addWorker(Worker worker) {
        if (workerRepository.existsByPhone(worker.getPhone())) {
            throw new IllegalArgumentException(
                    "Worker with phone " + worker.getPhone() + " already exists.");
        }
        return workerRepository.save(worker);
    }

    /**
     * Update a worker's profile. The active-workers cache stores the worker's name, so if they
     * are currently clocked in we refresh that entry to invalidate the now-stale name
     * (wage rate and designation aren't cached, so nothing else needs touching).
     */
    @Transactional
    public Worker updateWorker(Long id, String name, Designation designation, BigDecimal dailyWageRate) {
        Worker worker = getWorker(id);
        worker.setName(name);
        worker.setDesignation(designation);
        worker.setDailyWageRate(dailyWageRate);
        Worker saved = workerRepository.save(worker);

        activeWorkerCache.refreshWorkerName(id, name);
        return saved;
    }

    @Transactional
    public void deactivateWorker(Long id) {
        Worker worker = getWorker(id);
        worker.setActive(false);
        workerRepository.save(worker);
    }
}
