package io.mugen.huayuan.word;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class WordService {
    private final WordRepository repository;

    public WordService(WordRepository repository) {
        this.repository = repository;
    }

    public List<WordResponse> findAll(String query) {
        List<Word> words = (query == null || query.isBlank())
                ? repository.findAll(Sort.by("id"))
                : repository.search(query.trim());
        return words.stream().map(WordResponse::from).toList();
    }

    public List<WordWithSentences> findAllWithSentences() {
        return repository.findAllWithSentences().stream().map(WordWithSentences::from).toList();
    }

    public WordResponse findById(Long id) {
        return repository.findById(id)
                .map(WordResponse::from)
                .orElseThrow(() -> new WordNotFoundException(id));
    }

    @Transactional
    public WordResponse create(CreateWordRequest request) {
        if(repository.existsByHanzi(request.hanzi())) {
            throw new DuplicateWordException(request.hanzi());
        }
        Word saved = repository.save(new Word(request.hanzi(), request.pinyin(), request.meaning()));
        return WordResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new WordNotFoundException(id);
        }
        repository.deleteById(id);
    }
}
