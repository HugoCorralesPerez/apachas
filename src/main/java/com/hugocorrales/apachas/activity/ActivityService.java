package com.hugocorrales.apachas.activity;

import java.util.List;

import com.hugocorrales.apachas.group.Member;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityService {

    private final ActivityRepository repository;

    public ActivityService(ActivityRepository repository) {
        this.repository = repository;
    }

    /** MANDATORY: el apunte se guarda en la misma transacción que el cambio, o no se guarda ninguno. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Member actor, String message) {
        repository.save(new Activity(actor.getGroup().getId(), actor.getDisplayName(), message));
    }

    @Transactional(readOnly = true)
    public List<Activity> latest(Long groupId) {
        return repository.findTop50ByGroupIdOrderByIdDesc(groupId);
    }
}
