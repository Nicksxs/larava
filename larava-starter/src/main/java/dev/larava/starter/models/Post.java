package dev.larava.starter.models;

public record Post(long id, long userId, String title, String body, boolean published, String createdAt) {}
