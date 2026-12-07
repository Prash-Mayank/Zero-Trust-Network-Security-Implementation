package edu.galgotias.zerotrust.baseline.store;

import edu.galgotias.zerotrust.baseline.model.RecordItem;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;

@Service
public class RecordStore {

    private final AtomicLong ids = new AtomicLong();
    private final Map<Long, RecordItem> items = new ConcurrentHashMap<>();

    public RecordItem add(String owner, String text) {
        long id = ids.incrementAndGet();
        RecordItem item = new RecordItem(id, owner, text, Instant.now());
        items.put(id, item);
        return item;
    }

    public List<RecordItem> all() {
        return items.values().stream().sorted(Comparator.comparingLong(RecordItem::id)).toList();
    }

    public List<RecordItem> ownedBy(String owner) {
        return all().stream().filter(item -> item.owner().equals(owner)).toList();
    }

    public Optional<RecordItem> find(long id) {
        return Optional.ofNullable(items.get(id));
    }

    public boolean remove(long id) {
        return items.remove(id) != null;
    }
}
