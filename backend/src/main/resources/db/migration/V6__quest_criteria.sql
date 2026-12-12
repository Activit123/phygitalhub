-- Criterii automate pentru quest-uri: progresul vine din bonurile înregistrate la casă.
--   MANUAL          personalul apasă „+1 progres”
--   VISITS          fiecare bon = +1 (target = număr de vizite)
--   SPEND_RON       progres = lei cheltuiți (target = total lei)
--   RECEIPT_MIN_RON un bon de cel puțin min_ron lei = +1
-- Perioada: ONCE (o singură dată), WEEKLY, MONTHLY (progresul pornește de la zero în fiecare perioadă).
ALTER TABLE quests ADD COLUMN criterion VARCHAR(20) DEFAULT 'MANUAL' NOT NULL;
ALTER TABLE quests ADD COLUMN period VARCHAR(10) DEFAULT 'ONCE' NOT NULL;
ALTER TABLE quests ADD COLUMN min_ron INTEGER;
ALTER TABLE quests ADD CONSTRAINT ck_quest_criterion CHECK (criterion IN ('MANUAL', 'VISITS', 'SPEND_RON', 'RECEIPT_MIN_RON'));
ALTER TABLE quests ADD CONSTRAINT ck_quest_period CHECK (period IN ('ONCE', 'WEEKLY', 'MONTHLY'));
ALTER TABLE quests ADD CONSTRAINT ck_quest_min_ron CHECK (criterion <> 'RECEIPT_MIN_RON' OR min_ron > 0);

ALTER TABLE quest_progress ADD COLUMN period_key VARCHAR(10) DEFAULT 'ONCE' NOT NULL;
ALTER TABLE quest_progress ADD COLUMN version BIGINT DEFAULT 0 NOT NULL;
ALTER TABLE quest_progress DROP CONSTRAINT uq_quest_progress;
ALTER TABLE quest_progress ADD CONSTRAINT uq_quest_progress UNIQUE (tenant_id, quest_id, user_id, period_key);
