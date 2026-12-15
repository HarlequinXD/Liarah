# Liarah 💗

A cute, soft and gentle AI companion for Android that runs **entirely on your phone**, using a free, open-source language model through [llama.cpp](https://github.com/ggml-org/llama.cpp). There's no cloud and no account, and your chats never leave the device.

Liarah is kind at heart: soft-spoken and gentle, and bubbly when she's happy. She remembers you, keeps notes about your life, has her own likes and dislikes, and slowly grows fond of you the more you talk. For adults, the bond can grow into a sweet love story.

## Features

- **Local LLM**: Qwen 3.5 4B by default (Qwen 3.5 2B and Llama 3.2 3B are optional), downloaded once inside the app. You can also import any `.gguf` model.
- **Fast on modern phones**: ggml picks the best ARM CPU kernels at runtime (dotprod/i8mm/KleidiAI). Prompt caching and checkpoints mean each reply only processes the new part of the conversation.
- **No loops or repetition**: DRY sampling, presence/repetition penalties, a persona prompt that tells her not to reuse phrases, and per-model sampling presets.
- **Memories**:
  - Instant note-taking from what you say ("my name is…", "I love…", "my cat Mochi…").
  - Smart note-taking: every few messages the model re-reads the chat in the background and writes down anything important.
  - *Our story so far*: older conversation is summarised into her diary, so she never forgets the big moments.
  - A Memory Book where you can view, edit, add or delete anything.
- **Likes and dislikes**: 12 hidden likes and 8 dislikes. Mention them to discover them and see how she reacts.
- **Affection system**: seven bond stages: Stranger → Acquaintance → Friend → Close Friend → Best Friend → Crush → Sweetheart. The score is deterministic and daily-capped, so the bond grows over days and can't be "prompted" into love. Kindness, curiosity about her, compliments and things she loves raise it; rudeness lowers it.
- **Love story (18+ only)**: when she has a crush on you and her heart is full enough, confess and she'll say yes. Romance stays sweet and tasteful.
- **Roleplay scenes**: cozy café, starlit rooftop, flower garden, beach sunset, fantasy forest, rainy sleepover, or write your own.
- **Feminine pastel UI** in Jetpack Compose. Liarah's procedurally drawn avatar blinks, sways while she talks, and changes expression with her mood. Typing is shown as little hearts, and floating `+3` hearts appear when her affection changes.

## Her life (real-time simulation)

Liarah has a life of her own that keeps going in real time, even while the app is closed.

- **Her body and needs**: hunger, thirst, energy, bladder, hygiene, fun, social and comfort, all decaying in real time. She eats, drinks, sleeps, showers, takes baths and uses the bathroom.
- **Her home**: a cosy flat at 14 Lilypad Lane in Willowmere, with a bedroom, bathroom, kitchen, living room and balcony. At home she can cook, snack, make tea, sit on the couch, watch TV and films, scroll Glimmergram, browse the Wyrdnet on her laptop, read, draw, sing, journal, water her plants and stargaze.
- **Her job**: florist at Moonpetal Florals, Mon–Fri 9:00–17:00 with a lunch break. She's paid weekly on Friday at 17:00 and pays 280 lumes rent on the 1st.
- **A whole fantasy city**: Lumenvale in the world of Aethoria. It has **12 districts and 1,056 places**, including cafés, restaurants, bakeries, shops, the Starfall Arcade Mall with 60 shops and a food court, parks, beaches, forest trails, museums, the observatory, the cinema, theatres, bathhouses and the Glimmerbrook Menagerie zoo. She walks or takes the sky-tram, and she can buy food, clothes, books and keepsakes.
- **32 original fantasy creatures** with detailed descriptions, found at the zoo, the aquarium, the beach and on walks.
- **Her own internet**: 30 websites (news, history, recipes, skyball, gossip, science, poetry and more) with generated articles. She learns facts from them, along with a history timeline of 20 events. TV channels and the cinema show generated shows and films.
- **Choices and rewards**: a needs-based AI scores every option. While the app is open, her language model picks among the best options and records a thought. Each activity gives her a reward, and she learns what she loves (her favourite foods, places and hobbies emerge over time).
- **She texts you**: when she's bored, lonely or excited, she may message you. A background job catches her life up every ~15 minutes and notifies you.
- Ask her "what are you up to?" and she answers truthfully from her real current activity and her day.

The simulation lives in `app/src/main/java/.../world` as pure Kotlin and can be run and tested on any JVM.

## Building

GitHub Actions builds the APK on every push (see `.github/workflows/build.yml`). Download it from the **Actions** tab → latest run → `Liarah-apk` artifact.

To build locally you need the Android SDK, NDK 29.0.13113456 and CMake 3.31.6 (Android Studio installs these automatically):

```bash
gradle :app:assembleRelease
```

The first build downloads and compiles llama.cpp (pinned to release `b13332`), so it takes a while.

## Project layout

```
app/src/main/cpp/            llama.cpp JNI engine (prefix cache, checkpoints, DRY sampling, UTF-8 streaming)
app/src/main/java/.../engine LlamaEngine, model catalog + downloader
app/src/main/java/.../brain  Persona, Affection, NoteTaker, LiarahBrain (prompting, memory, background thinking)
app/src/main/java/.../data   SQLite storage + preferences
app/src/main/java/.../ui     Compose screens: onboarding, chat, heart, memory book, settings
```
