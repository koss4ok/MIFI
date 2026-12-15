package ru.mifi.referral.service;

public record RegistrationResult(long id, String login, String referralCode, Long referrerId) {
}
