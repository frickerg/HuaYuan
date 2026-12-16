-- Content (imported from content/units.json at startup)
create table unit (
    id                  int primary key,
    position            int not null unique,
    title               varchar(200) not null,
    intro_what          varchar(4000) not null,
    intro_culture       varchar(4000) not null,
    intro_pronunciation varchar(4000) not null
);

create table name_entry (
    hanzi  varchar(20) primary key,
    pinyin varchar(60) not null,
    note   varchar(500)
);

create table word (
    id              int auto_increment primary key,
    unit_id         int not null references unit (id),
    hanzi           varchar(20) not null unique,
    pinyin          varchar(60) not null,
    pinyin_numbered varchar(60) not null,
    meaning         varchar(300) not null,
    part_of_speech  varchar(40),
    note            varchar(500),
    frequency_rank  int not null
);

create table tone_item (
    id            varchar(40) primary key,
    unit_id       int not null references unit (id),
    position      int not null,
    grp           varchar(40) not null,
    hanzi         varchar(20) not null,
    pinyin        varchar(60) not null,
    spoken_tones  varchar(20) not null,
    written_tones varchar(20),
    meaning       varchar(200),
    note          varchar(500)
);

create table grammar_point (
    id             varchar(40) primary key,
    unit_id        int not null references unit (id),
    position       int not null,
    title          varchar(200) not null,
    pattern        varchar(300) not null,
    explanation    varchar(4000) not null,
    contrast_group varchar(40),
    introduced_at  bigint
);

create table grammar_example (
    id               int auto_increment primary key,
    grammar_point_id varchar(40) not null references grammar_point (id),
    position         int not null,
    hanzi            varchar(200) not null,
    pinyin           varchar(300) not null,
    translation      varchar(300) not null,
    note             varchar(500),
    cloze_answer     varchar(20) not null,
    cloze_choices    varchar(200) not null
);

create table dialogue (
    id        int auto_increment primary key,
    unit_id   int not null unique references unit (id),
    title     varchar(200) not null,
    topic     varchar(200) not null,
    setting   varchar(1000),
    speaker_a varchar(40) not null,
    speaker_b varchar(40) not null
);

create table dialogue_line (
    id          int auto_increment primary key,
    dialogue_id int not null references dialogue (id),
    position    int not null,
    speaker     char(1) not null check (speaker in ('A', 'B')),
    hanzi       varchar(300) not null,
    pinyin      varchar(500) not null,
    translation varchar(500) not null
);

create table dialogue_question (
    id           int auto_increment primary key,
    dialogue_id  int not null references dialogue (id),
    position     int not null,
    question     varchar(500) not null,
    choices      varchar(2000) not null,
    answer_index int not null
);

-- Cards and scheduling
create table card (
    id                 int auto_increment primary key,
    type               varchar(30) not null,
    queue              varchar(10) not null check (queue in ('MAIN', 'PRACTICE')),
    unit_id            int not null references unit (id),
    item_key           varchar(60) not null, -- what the daily limits count: word:1, tone:t-ma1, gp:g1-shi
    source_key         varchar(60) not null, -- one word, tone item, example or line: siblings share it
    word_id            int references word (id),
    tone_item_id       varchar(40) references tone_item (id),
    grammar_example_id int references grammar_example (id),
    dialogue_line_id   int references dialogue_line (id),
    constraint card_one_source check (
        (case when word_id is null then 0 else 1 end)
      + (case when tone_item_id is null then 0 else 1 end)
      + (case when grammar_example_id is null then 0 else 1 end)
      + (case when dialogue_line_id is null then 0 else 1 end) = 1)
);

create table review_state (
    card_id       int primary key references card (id),
    due_at        bigint,
    interval_days int not null default 0,
    ease          double not null default 2.5,
    repetitions   int not null default 0,
    lapses        int not null default 0,
    introduced_at bigint
);

create table review_log (
    id             int auto_increment primary key,
    card_id        int not null references card (id),
    grade          varchar(10) not null,
    reviewed_at    bigint not null,
    previous_state varchar(500)
);

-- Progress (single local user)
create table learning_progress (
    id              int primary key,
    current_unit_id int not null references unit (id),
    current_step    varchar(20) not null,
    intro_seen      boolean not null,
    day_offset      int not null default 0 -- demo tool: "skip to tomorrow"
);

create table unit_completion (
    unit_id      int primary key references unit (id),
    completed_at bigint not null
);

create table dialogue_listen (
    id          int auto_increment primary key,
    dialogue_id int not null references dialogue (id),
    listened_at bigint not null
);

create table quiz_attempt (
    id          int auto_increment primary key,
    dialogue_id int not null references dialogue (id),
    score       int not null,
    total       int not null,
    taken_at    bigint not null
);
