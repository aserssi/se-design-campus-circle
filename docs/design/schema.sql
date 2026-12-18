-- 校圈概要设计，MySQL 8.4 / InnoDB。仅在空白的测试库内执行。应用和数据库连接统一使用 UTC。
-- 公开内容共用一个编号。各子表沿用 content.id，作者只记录在业务表。
CREATE TABLE student (
  id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  nickname VARCHAR(64) NOT NULL,
  push_enabled BOOLEAN NOT NULL DEFAULT FALSE,
  CHECK (CHAR_LENGTH(TRIM(nickname)) > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE role_grant (
  student_id INT UNSIGNED NOT NULL,
  role_code ENUM('EXPERIENCE_REVIEW','REPORT_HANDLE') NOT NULL,
  PRIMARY KEY (student_id, role_code),
  FOREIGN KEY (student_id) REFERENCES student(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE content (
  id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  kind ENUM('RECRUITMENT','HELP','REPLY','FOUND','EXPERIENCE') NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  KEY ix_content_time (kind, created_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- A. 结伴招募。人数由发起者和已通过的申请计算。
CREATE TABLE recruitment (
  id INT UNSIGNED PRIMARY KEY,
  owner_id INT UNSIGNED NOT NULL,
  category VARCHAR(40) NOT NULL,
  title VARCHAR(120) NOT NULL,
  description TEXT NOT NULL,
  campus VARCHAR(40) NOT NULL,
  capacity SMALLINT UNSIGNED NOT NULL,
  deadline DATETIME(3) NOT NULL,
  share_contact BOOLEAN NOT NULL DEFAULT FALSE,
  contact_cipher VARBINARY(1024),
  end_code ENUM('CLOSED','CANCELLED','EXPIRED'),
  end_reason VARCHAR(240),
  ended_at DATETIME(3),
  FOREIGN KEY (id) REFERENCES content(id),
  FOREIGN KEY (owner_id) REFERENCES student(id),
  KEY ix_recruit_filter (campus, category, ended_at, deadline),
  CHECK (capacity >= 2),
  CHECK (CHAR_LENGTH(TRIM(title)) > 0 AND CHAR_LENGTH(TRIM(description)) > 0),
  CHECK (share_contact OR contact_cipher IS NULL),
  CHECK ((ended_at IS NULL AND end_code IS NULL AND end_reason IS NULL)
      OR (ended_at IS NOT NULL AND end_code IS NOT NULL AND end_reason IS NOT NULL
          AND CHAR_LENGTH(TRIM(end_reason)) > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE application (
  id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  recruitment_id INT UNSIGNED NOT NULL,
  applicant_id INT UNSIGNED NOT NULL,
  note VARCHAR(300) NOT NULL DEFAULT '',
  share_contact BOOLEAN NOT NULL DEFAULT FALSE,
  contact_cipher VARBINARY(1024),
  status ENUM('PENDING','APPROVED','FULL','EXPIRED','CLOSED') NOT NULL DEFAULT 'PENDING',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  decided_at DATETIME(3),
  FOREIGN KEY (recruitment_id) REFERENCES recruitment(id),
  FOREIGN KEY (applicant_id) REFERENCES student(id),
  UNIQUE KEY uq_application (recruitment_id, applicant_id),
  KEY ix_application_queue (recruitment_id, status, id),
  CHECK (share_contact OR contact_cipher IS NULL),
  CHECK ((status = 'PENDING') = (decided_at IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE direct_message (
  id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  application_id INT UNSIGNED NOT NULL,
  sender_id INT UNSIGNED NOT NULL,
  body VARCHAR(2000) NOT NULL,
  sent_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  FOREIGN KEY (application_id) REFERENCES application(id),
  FOREIGN KEY (sender_id) REFERENCES student(id),
  KEY ix_conversation (application_id, id),
  CHECK (CHAR_LENGTH(TRIM(body)) > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- B. 回复数、最新回复时间、求助进度和领取状态按事实记录计算。
CREATE TABLE help_post (
  id INT UNSIGNED PRIMARY KEY,
  author_id INT UNSIGNED NOT NULL,
  category VARCHAR(40) NOT NULL,
  title VARCHAR(120) NOT NULL,
  background TEXT NOT NULL,
  needed TEXT NOT NULL,
  meeting_place VARCHAR(120),
  deadline DATETIME(3),
  FOREIGN KEY (id) REFERENCES content(id),
  FOREIGN KEY (author_id) REFERENCES student(id),
  CHECK (CHAR_LENGTH(TRIM(needed)) > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE help_reply (
  id INT UNSIGNED PRIMARY KEY,
  post_id INT UNSIGNED NOT NULL,
  author_id INT UNSIGNED NOT NULL,
  body TEXT NOT NULL,
  FOREIGN KEY (id) REFERENCES content(id),
  FOREIGN KEY (post_id) REFERENCES help_post(id),
  FOREIGN KEY (author_id) REFERENCES student(id),
  KEY ix_reply_post (post_id, id),
  CHECK (CHAR_LENGTH(TRIM(body)) > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE help_resolution (
  post_id INT UNSIGNED PRIMARY KEY,
  explanation VARCHAR(1000) NOT NULL,
  confirmed_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  FOREIGN KEY (post_id) REFERENCES help_post(id),
  CHECK (CHAR_LENGTH(TRIM(explanation)) > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE found_post (
  id INT UNSIGNED PRIMARY KEY,
  author_id INT UNSIGNED NOT NULL,
  item_category VARCHAR(60) NOT NULL,
  campus VARCHAR(40) NOT NULL,
  approximate_place VARCHAR(120) NOT NULL,
  found_on DATE NOT NULL,
  pickup_method VARCHAR(240) NOT NULL,
  FOREIGN KEY (id) REFERENCES content(id),
  FOREIGN KEY (author_id) REFERENCES student(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE claim_record (
  post_id INT UNSIGNED PRIMARY KEY,
  confirmed_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  FOREIGN KEY (post_id) REFERENCES found_post(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- C. 发布、组合筛选、亲测有效、核验和读者反馈。
CREATE TABLE experience (
  id INT UNSIGNED PRIMARY KEY,
  author_id INT UNSIGNED NOT NULL,
  title VARCHAR(120) NOT NULL,
  body TEXT NOT NULL,
  term VARCHAR(40) NOT NULL,
  original_url VARCHAR(2048),
  FOREIGN KEY (id) REFERENCES content(id),
  FOREIGN KEY (author_id) REFERENCES student(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE tag (
  id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  kind ENUM('COURSE','DEPARTMENT','TYPE') NOT NULL,
  label VARCHAR(80) NOT NULL,
  UNIQUE KEY uq_tag (kind, label)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE experience_tag (
  experience_id INT UNSIGNED NOT NULL,
  tag_id INT UNSIGNED NOT NULL,
  PRIMARY KEY (experience_id, tag_id),
  KEY ix_tag_lookup (tag_id, experience_id),
  FOREIGN KEY (experience_id) REFERENCES experience(id),
  FOREIGN KEY (tag_id) REFERENCES tag(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE experience_vote (
  experience_id INT UNSIGNED NOT NULL,
  student_id INT UNSIGNED NOT NULL,
  voted_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (experience_id, student_id),
  FOREIGN KEY (experience_id) REFERENCES experience(id),
  FOREIGN KEY (student_id) REFERENCES student(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE experience_check (
  id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  experience_id INT UNSIGNED NOT NULL,
  reviewer_id INT UNSIGNED NOT NULL,
  kind ENUM('SELF','OFFICIAL') NOT NULL,
  checked_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  official_url VARCHAR(2048),
  document_no VARCHAR(100),
  FOREIGN KEY (experience_id) REFERENCES experience(id),
  FOREIGN KEY (reviewer_id) REFERENCES student(id),
  KEY ix_check_time (experience_id, kind, checked_at, id),
  CHECK ((kind = 'SELF' AND official_url IS NULL AND document_no IS NULL)
      OR (kind = 'OFFICIAL' AND (CHAR_LENGTH(TRIM(COALESCE(official_url,''))) > 0
                            OR CHAR_LENGTH(TRIM(COALESCE(document_no,''))) > 0)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE feedback (
  id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  experience_id INT UNSIGNED NOT NULL,
  reporter_id INT UNSIGNED NOT NULL,
  reason VARCHAR(100) NOT NULL,
  note VARCHAR(50) NOT NULL,
  submitted_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  FOREIGN KEY (experience_id) REFERENCES experience(id),
  FOREIGN KEY (reporter_id) REFERENCES student(id),
  CHECK (CHAR_LENGTH(TRIM(note)) > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE feedback_review (
  feedback_id INT UNSIGNED PRIMARY KEY,
  reviewer_id INT UNSIGNED NOT NULL,
  result ENUM('INVALID','UNVERIFIED') NOT NULL,
  public_basis VARCHAR(500) NOT NULL,
  reviewed_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  FOREIGN KEY (feedback_id) REFERENCES feedback(id),
  FOREIGN KEY (reviewer_id) REFERENCES student(id),
  CHECK (CHAR_LENGTH(TRIM(public_basis)) > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- D. 每个内容最多隐藏一次。保留决定可以有多次。
CREATE TABLE content_action (
  id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  content_id INT UNSIGNED NOT NULL,
  action_kind ENUM('HIDE','KEEP') NOT NULL,
  acted_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  hide_slot TINYINT GENERATED ALWAYS AS (IF(action_kind = 'HIDE', 1, NULL)) VIRTUAL,
  FOREIGN KEY (content_id) REFERENCES content(id),
  UNIQUE KEY uq_once_hidden (content_id, hide_slot)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 一个编号下保存私密材料和可选的结案结果。不同受众使用不同的返回对象。
CREATE TABLE report (
  id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  content_id INT UNSIGNED NOT NULL,
  reporter_id INT UNSIGNED NOT NULL,
  reason VARCHAR(120) NOT NULL,
  private_note VARCHAR(1000),
  submitted_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  handler_id INT UNSIGNED,
  resolution ENUM('HIDE','KEEP','LINKED','CONFIRMED_HIDDEN','UNVERIFIED_HIDDEN'),
  public_reason VARCHAR(500),
  closed_at DATETIME(3),
  action_id INT UNSIGNED,
  open_slot TINYINT GENERATED ALWAYS AS (IF(closed_at IS NULL, 1, NULL)) VIRTUAL,
  FOREIGN KEY (content_id) REFERENCES content(id),
  FOREIGN KEY (reporter_id) REFERENCES student(id),
  FOREIGN KEY (handler_id) REFERENCES student(id),
  FOREIGN KEY (action_id) REFERENCES content_action(id),
  UNIQUE KEY uq_open_report (reporter_id, content_id, open_slot),
  KEY ix_review_queue (closed_at, submitted_at, id),
  CHECK ((closed_at IS NULL AND handler_id IS NULL AND resolution IS NULL
          AND public_reason IS NULL AND action_id IS NULL)
      OR (closed_at IS NOT NULL AND handler_id IS NOT NULL AND resolution IS NOT NULL
          AND public_reason IS NOT NULL AND CHAR_LENGTH(TRIM(public_reason)) > 0
          AND ((resolution IN ('HIDE','KEEP','LINKED') AND action_id IS NOT NULL)
            OR (resolution IN ('CONFIRMED_HIDDEN','UNVERIFIED_HIDDEN') AND action_id IS NULL))))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 每条站内通知恰有一个来源，接收人由来源的作者确定。
CREATE TABLE notice (
  id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  application_id INT UNSIGNED UNIQUE,
  feedback_id INT UNSIGNED UNIQUE,
  action_id INT UNSIGNED UNIQUE,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  FOREIGN KEY (application_id) REFERENCES application(id),
  FOREIGN KEY (feedback_id) REFERENCES feedback(id),
  FOREIGN KEY (action_id) REFERENCES content_action(id),
  CHECK ((application_id IS NOT NULL) + (feedback_id IS NOT NULL) + (action_id IS NOT NULL) = 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE push_outbox (
  notice_id INT UNSIGNED PRIMARY KEY,
  next_attempt_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  attempts INT UNSIGNED NOT NULL DEFAULT 0,
  accepted_at DATETIME(3),
  FOREIGN KEY (notice_id) REFERENCES notice(id),
  KEY ix_push_ready (accepted_at, next_attempt_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
