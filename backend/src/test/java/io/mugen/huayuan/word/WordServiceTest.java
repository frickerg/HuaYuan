package io.mugen.huayuan.word;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class WordServiceTest {
    @Mock
    WordRepository repository;

    @InjectMocks // echtes Object, welches wir injizieren
    WordService service;

    @Test
    public void findByIdThrowsWhenMissing() {
        when(repository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(42L))
                .isInstanceOf(WordNotFoundException.class)
                .hasMessage("Word 42 not found");
    }

    @Test
    public void createRejectsDuplicates() {
        when(repository.existsByHanzi("茶")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateWordRequest("茶", "chá", "tea")))
                .isInstanceOf(DuplicateWordException.class);
        verify(repository, never()).save(any());
    }

    @Test
    public void createSavesNewWord() {
        when(repository.existsByHanzi("茶")).thenReturn(false);
        when(repository.save(any(Word.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WordResponse created = service.create(new CreateWordRequest("茶", "chá", "tea"));

        assertThat(created.hanzi()).isEqualTo("茶");
    }
}
