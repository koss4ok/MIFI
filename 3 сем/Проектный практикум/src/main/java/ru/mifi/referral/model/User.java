package ru.mifi.referral.model;

public record User(long id, String login, String referralCode, String createdAt) {
}
