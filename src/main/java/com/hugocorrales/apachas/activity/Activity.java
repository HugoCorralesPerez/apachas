package com.hugocorrales.apachas.activity;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** Una línea del historial del grupo. Guarda texto, así sobrevive a que se borre el gasto. */
@Entity
public class Activity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long groupId;
    private String actorName;
    private String message;
    private Instant createdAt = Instant.now();

    protected Activity() {
    }

    public Activity(Long groupId, String actorName, String message) {
        this.groupId = groupId;
        this.actorName = actorName;
        this.message = message;
    }

    public Long getId() {
        return id;
    }

    public String getActorName() {
        return actorName;
    }

    public String getMessage() {
        return message;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
