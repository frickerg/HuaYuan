package io.mugen.huayuan.review;

import io.mugen.huayuan.content.Views.*;

/** One card, ready to show. Exactly one of word, tone, example or line is set. */
public record CardView(int id, String type, String queue, boolean isNew, int unitId, WordView word, ToneView tone,
                       ExampleCard example, LineCard line) {
}
