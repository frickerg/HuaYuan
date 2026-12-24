package io.mugen.huayuan.word;

import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class WordService {
    private final Map<Long, WordResponse> words = new ConcurrentHashMap<>();
    private final AtomicLong nextId = new AtomicLong(1);

    public WordService() {
        create(new CreateWordRequest("你好", "nǐ hǎo", "hello"));
        create(new CreateWordRequest("茶", "chá", "tea"));
    }

    public List<WordResponse> findAll(String query) {
        return words.values().stream()
                .filter(w -> query == null || query.isBlank() || w.meaning().contains(query))
                .sorted(Comparator.comparing(WordResponse::id))
                .toList();
    }

    public WordResponse findById(Long id) {
        WordResponse word = words.get(id);
        if(word == null) {
            throw new WordNotFoundException(id);
        }
        return word;
    }

    public WordResponse create(CreateWordRequest request) {
        boolean exists = words.values().stream().anyMatch(w -> w.hanzi().equals(request.hanzi()));
        if(exists) {
            throw new DuplicateWordException(request.hanzi());
        }
        long id = nextId.getAndIncrement();
        WordResponse word = new WordResponse(id, request.hanzi(), request.pinyin(), request.meaning());
        words.put(id, word);
        return word;
    }

    public void delete(Long id) {
        if (words.remove(id) == null) {
            throw new WordNotFoundException(id);
        }
    }
}
