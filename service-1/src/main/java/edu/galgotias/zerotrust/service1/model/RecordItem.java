package edu.galgotias.zerotrust.service1.model;

import java.time.Instant;

public record RecordItem(long id, String owner, String text, Instant createdAt) {
}
