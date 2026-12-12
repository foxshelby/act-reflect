package com.actreflect.body.app;

import com.actreflect.body.domain.Exercise;

import java.time.LocalDate;

/** 页面上提交的一条训练。片重是单边、不含杠铃。 */
public record WorkoutDraft(
        LocalDate performedOn,
        Exercise mainLift,
        long perSideMilli,
        Integer reps,
        Integer sets,
        String note) {
}
