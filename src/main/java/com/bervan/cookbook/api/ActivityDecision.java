package com.bervan.cookbook.api;

import java.time.LocalDate;
import java.util.UUID;

public record ActivityDecision(LocalDate date, UUID activityReviewId, Integer previousKcal,
                               String previousSource, Integer activityKcal, String activitySource) {}
