package io.mugen.huayuan.word;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateWordRequest (
        @NotBlank @Size(max = 20) String hanzi,
        @NotBlank @Size(max = 60) String pinyin,
        @NotBlank @Size(max = 255) String meaning) {
}
