package com.hugocorrales.apachas.activity;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ActivityRepository extends JpaRepository<Activity, Long> {

    List<Activity> findTop50ByGroupIdOrderByIdDesc(Long groupId);

    @Modifying
    @Query("delete from Activity a where a.groupId = :groupId")
    void deleteByGroup(Long groupId);
}
