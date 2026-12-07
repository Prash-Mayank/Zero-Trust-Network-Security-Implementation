package edu.galgotias.zerotrust.baseline.model;

import java.time.Instant;

public record RecordItem(long id, String owner, String text, Instant createdAt) {
}
