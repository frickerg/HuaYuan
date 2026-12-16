# Audio: choosing a text-to-speech voice

HuaYuan needs pronunciation audio for the 500 HSK 3.0 level 1 words and for every dialogue line. The goal is **lively, natural, pleasant Mandarin**. The audio is generated once and the files are stored locally (`media/audio/`); the app only serves stored files.

**Status: undecided.** The built-in macOS voices (`say`) were tried and rejected: they sound robotic.

## Candidates

| Option | Why | Cost | Can the audio be published? |
|---|---|---|---|
| **MiniMax Speech** (cloud) | Repeatedly named among the best for Mandarin in 2026 comparisons; a Chinese company with native voices | Pay per use; small for ~500 words + dialogues | Check their terms |
| **Azure AI Speech** (cloud) | Many `zh-CN` voices; some have speaking styles such as *cheerful*. Supports SSML, so the reading of characters like 了/还/行 can be forced from pinyin | Pay per character; the whole HSK 1 set is small | Paid tier only. Per a quote of Microsoft's terms in a Q&A thread, the free tier grants no rights to use the output |
| **CosyVoice 3** (open source, runs on the Mac) | Made by Alibaba with Mandarin as a first-class language; Apache 2.0 licence; runs on Apple Silicon (MLX and Rust/Metal ports) | Free | Very likely, if the voice used may be used. It can imitate any voice from a short sample, so never use someone's voice without their consent |
| ~~macOS `say`~~ | Rejected: robotic. Its licence is also personal, non-commercial use only, with no publishing | Free | No |

## Trade-off

- **Cloud:**
  - **Pros:** best quality with the least setup.
  - **Cons:** you need an account and an API key, there's a small fee, and the provider's terms decide whether the audio may be published.
- **Local (CosyVoice 3):**
  - **Pros:** free, nothing leaves the Mac, and the licence is permissive, so the audio could even be committed to a public repo.
  - **Cons:** more setup (Python or MLX, a model of about 2 GB), quality that varies more, and the tones need careful listening.

The rankings above come mostly from vendor blogs and forum answers: treat them as hints, and check the licence in each provider's own terms before choosing.

## How to decide: a listening test

1. Choose 2 or 3 candidates.
2. Generate the same samples with each one:
   - **words:** 你好, 谢谢, 中国, plus one character with several readings, such as 了 or 还;
   - **the dialogue:**

     > A: 你好！ B: 你好！
     > A: 你叫什么名字？ B: 我叫王明。你呢？
     > A: 我叫李月。你是中国人吗？ B: 是，我是中国人。你喝茶吗？
     > A: 谢谢，我喝茶。

   - each candidate uses one female voice (speaker A) and one male voice (speaker B). Try a lively or cheerful style where the candidate offers one.
3. Save them as `media/audio-samples/<candidate>/…`, and keep that folder out of git.
4. Listen, and judge:
   - the tones are correct, including the neutral tone (谢谢 → xièxie);
   - it sounds natural and lively, not flat;
   - the two speakers sound clearly different;
   - the reading of characters with several readings is right.
5. Record the winner below. Then update task 4 in [TODO.md](TODO.md): the generation pipeline (manifest, content-hash file names, `media/audio/`, listening review) stays the same, and only the generator changes.

**API keys:** never store them in any file. Cloud keys are read from environment variables set in your own shell (for example `MINIMAX_API_KEY`, `AZURE_SPEECH_KEY` and `AZURE_SPEECH_REGION`). See the rule in [TODO.md](TODO.md).

## Decision

- Chosen tool: _to be decided_
- Voices: _to be decided_
- Licence checked (can the audio be published?): _to be decided_

## Sources

- [Mandarin TTS in 2026: MiniMax 2.8 and Qwen3-TTS](https://okmiku.com/blog/mandarin-tts-dialect-routing-minimax-qwen3)
- [MiniMax Speech review](https://dev.to/musiciansj/minimax-speech-02-review-the-ai-tts-engine-that-beat-elevenlabs-2026-5a1d)
- [Best TTS models in 2026: benchmark-based comparison](https://www.marktechpost.com/2026/05/30/best-text-to-speech-tts-models-in-2026-a-benchmark-based-comparison/)
- [Fish Audio: TTS API comparison 2026](https://fish.audio/blog/text-to-speech-api-comparison-pricing-features/)
- [Azure: can generated audio be publicly redistributed?](https://learn.microsoft.com/answers/a/12933078)
- [Azure TTS code of conduct](https://learn.microsoft.com/en-us/legal/cognitive-services/speech-service/tts-code-of-conduct)
- [Azure TTS transparency note](https://learn.microsoft.com/en-us/legal/cognitive-services/speech-service/text-to-speech/transparency-note)
- [CosyVoice repository](https://github.com/qwenaudio/cosyvoice)
- [CosyVoice 3 paper](https://arxiv.org/abs/2505.17589v2)
- [CosyVoice 3 MLX 4-bit for Apple Silicon](https://huggingface.co/aufklarer/cosyvoice3-0.5b-mlx-4bit)
- [cosyvoice3.rs (Metal build)](https://github.com/SpenserCai/cosyvoice3.rs)
- macOS licence, section F "Voices": `/Library/Documentation/License.lpdf` on any Mac
