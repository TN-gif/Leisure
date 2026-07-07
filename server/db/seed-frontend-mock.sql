-- Seed MySQL with the original frontend mock initial state.
-- This script is intentionally scoped to the known mock/old-seed id ranges.
-- It can be re-run during local integration testing.

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

START TRANSACTION;

-- ---------------------------------------------------------------------
-- IAM users / roles / certifications
-- ---------------------------------------------------------------------
INSERT INTO bb_iam.iam_user
  (id, username, password_hash, email, nickname, phone, school, avatar_url, status,
   reputation, campus_verified, hunter_level, hunter_title, created_at, updated_at)
VALUES
  (1, 'admin',     '$2a$10$WPl8u4wooUY5nuwGbP9FPOwIY59cLhlUhS70UJrWBzz987Sn6hz8i', 'admin@campus.edu.cn',     '管理员',       '18800000000', '重庆大学', NULL, 'ACTIVE', 980, TRUE,  5, '金牌猎人', DATE_SUB(NOW(6), INTERVAL 241 HOUR), NOW(6)),
  (2, 'client01',  '$2a$10$WPl8u4wooUY5nuwGbP9FPOwIY59cLhlUhS70UJrWBzz987Sn6hz8i', 'client01@campus.edu.cn',  '星野委托人',   '18800000000', '重庆大学', NULL, 'ACTIVE', 760, TRUE,  2, '铜牌猎人', DATE_SUB(NOW(6), INTERVAL 242 HOUR), NOW(6)),
  (3, 'hunter01',  '$2a$10$WPl8u4wooUY5nuwGbP9FPOwIY59cLhlUhS70UJrWBzz987Sn6hz8i', 'hunter01@campus.edu.cn',  '铃音猎人',     '18800000000', '重庆大学', NULL, 'ACTIVE', 920, TRUE,  4, '金牌猎人', DATE_SUB(NOW(6), INTERVAL 243 HOUR), NOW(6)),
  (4, 'hunter02',  '$2a$10$WPl8u4wooUY5nuwGbP9FPOwIY59cLhlUhS70UJrWBzz987Sn6hz8i', 'hunter02@campus.edu.cn',  '安比猎人',     '18800000000', '重庆大学', NULL, 'ACTIVE', 875, TRUE,  3, '银牌猎人', DATE_SUB(NOW(6), INTERVAL 244 HOUR), NOW(6)),
  (5, 'jury01',    '$2a$10$WPl8u4wooUY5nuwGbP9FPOwIY59cLhlUhS70UJrWBzz987Sn6hz8i', 'jury01@campus.edu.cn',    '陪审员零号',   '18800000000', '重庆大学', NULL, 'ACTIVE', 890, TRUE,  3, '银牌猎人', DATE_SUB(NOW(6), INTERVAL 245 HOUR), NOW(6)),
  (6, 'newbie',    '$2a$10$WPl8u4wooUY5nuwGbP9FPOwIY59cLhlUhS70UJrWBzz987Sn6hz8i', 'newbie@campus.edu.cn',    '未认证新人',   '18800000000', '重庆大学', NULL, 'ACTIVE', 520, FALSE, 0, '见习猎人', DATE_SUB(NOW(6), INTERVAL 246 HOUR), NOW(6)),
  (7, 'pending01', '$2a$10$WPl8u4wooUY5nuwGbP9FPOwIY59cLhlUhS70UJrWBzz987Sn6hz8i', 'pending01@campus.edu.cn', '待审新人',     '18800000000', '重庆大学', NULL, 'ACTIVE', 610, FALSE, 1, '见习猎人', DATE_SUB(NOW(6), INTERVAL 247 HOUR), NOW(6))
ON DUPLICATE KEY UPDATE
  password_hash = VALUES(password_hash),
  email = VALUES(email),
  nickname = VALUES(nickname),
  phone = VALUES(phone),
  school = VALUES(school),
  avatar_url = VALUES(avatar_url),
  status = VALUES(status),
  reputation = VALUES(reputation),
  campus_verified = VALUES(campus_verified),
  hunter_level = VALUES(hunter_level),
  hunter_title = VALUES(hunter_title),
  updated_at = VALUES(updated_at);

DELETE FROM bb_iam.iam_user_role WHERE user_id IN (1,2,3,4,5,6,7);
INSERT INTO bb_iam.iam_user_role (user_id, role) VALUES
  (1, 'ADMIN'), (1, 'SUPER_ADMIN'),
  (2, 'USER'), (3, 'USER'), (4, 'USER'), (5, 'USER'), (6, 'USER'), (7, 'USER');

DELETE FROM bb_iam.iam_certification
WHERE user_id IN (2,3,4,5,7) OR id IN (1301,1302,1303,1304,1305);
INSERT INTO bb_iam.iam_certification
  (id, user_id, real_name, school, student_no, material_url, status,
   reviewer_id, review_comment, reviewed_at, created_at, updated_at)
VALUES
  (1301, 2, '星野',     '重庆大学', '2026000002', '/mock/images/cert.svg', 'APPROVED', 1, 'Mock seed certification approved', DATE_SUB(NOW(6), INTERVAL 90 HOUR),  DATE_SUB(NOW(6), INTERVAL 100 HOUR), NOW(6)),
  (1302, 3, '铃音',     '重庆大学', '2026000003', '/mock/images/cert.svg', 'APPROVED', 1, 'Mock seed certification approved', DATE_SUB(NOW(6), INTERVAL 90 HOUR),  DATE_SUB(NOW(6), INTERVAL 100 HOUR), NOW(6)),
  (1303, 4, '安比',     '重庆大学', '2026000004', '/mock/images/cert.svg', 'APPROVED', 1, 'Mock seed certification approved', DATE_SUB(NOW(6), INTERVAL 90 HOUR),  DATE_SUB(NOW(6), INTERVAL 100 HOUR), NOW(6)),
  (1304, 5, '零号',     '重庆大学', '2026000005', '/mock/images/cert.svg', 'APPROVED', 1, 'Mock seed certification approved', DATE_SUB(NOW(6), INTERVAL 90 HOUR),  DATE_SUB(NOW(6), INTERVAL 100 HOUR), NOW(6)),
  (1305, 7, '待审新人', '重庆大学', '2026000007', '/mock/images/cert.svg', 'PENDING',  NULL, NULL,                              NULL,                                  DATE_SUB(NOW(6), INTERVAL 100 HOUR), NOW(6));

-- ---------------------------------------------------------------------
-- Marketplace tasks / applications / contracts / evidences / favorites
-- ---------------------------------------------------------------------
DELETE FROM bb_marketplace.mkt_task_evidence
WHERE id IN (501,502,503) OR task_id IN (104,105,107);
DELETE FROM bb_marketplace.mkt_task_contract
WHERE id IN (301,302,303,304) OR task_id IN (104,105,106,107,201,202);
DELETE FROM bb_marketplace.mkt_task_application
WHERE id IN (201,202,203,204,205,601) OR task_id IN (101,102,104,105,107);
DELETE FROM bb_marketplace.mkt_task_favorite
WHERE (user_id IN (2,3) AND task_id IN (101,102,108)) OR id IN (1,2);
DELETE FROM bb_marketplace.mkt_task_history
WHERE (user_id IN (2,3) AND task_id IN (101,102,103,107)) OR id BETWEEN 1 AND 20;
DELETE FROM bb_marketplace.mkt_task
WHERE id IN (101,102,103,104,105,106,107,108,109,201,202);

INSERT INTO bb_marketplace.mkt_task
  (id, task_no, title, description, category, difficulty, bounty_amount, bounty_type,
   location, deadline, completion_standard, evidence_requirement, cover_image_url,
   status, publisher_id, publisher_name, publisher_avatar, assigned_hunter_id,
   application_count, view_count, safety_status, safety_score, safety_reason,
   safety_labels, review_comment, published_at, cancel_reason, created_at, updated_at, version)
VALUES
  (101, 'TASK-101', '帮我取南门咖啡并送到图书馆三楼', '帮我取南门咖啡并送到图书馆三楼。请按约定时间完成，并保留沟通记录与交付凭证。', 'ERRAND', 'F', 18, 'CASH',
   '南门咖啡店', DATE_ADD(NOW(6), INTERVAL 1 DAY), '按任务描述完成，经委托人验收通过。', '提交截图、文件或文字说明作为履约凭证。', '/src/assets/task-covers/coffee.png',
   'PUBLISHED', 2, '星野委托人', NULL, NULL, 1, 88, 'PASS', 18, '内容安全扫描通过，未命中高风险规则。', '正常委托', NULL, DATE_SUB(NOW(6), INTERVAL 29 HOUR), NULL, DATE_SUB(NOW(6), INTERVAL 29 HOUR), NOW(6), 0),
  (102, 'TASK-102', '高数期末突击辅导，两小时讲清楚重点', '高数期末突击辅导，两小时讲清楚重点。请按约定时间完成，并保留沟通记录与交付凭证。', 'STUDY', 'B', 120, 'CASH',
   '图书馆研讨间', DATE_ADD(NOW(6), INTERVAL 2 DAY), '按任务描述完成，经委托人验收通过。', '提交截图、文件或文字说明作为履约凭证。', '/src/assets/task-covers/math-cram.png',
   'PUBLISHED', 2, '星野委托人', NULL, NULL, 1, 176, 'PASS', 18, '内容安全扫描通过，未命中高风险规则。', '正常委托', NULL, DATE_SUB(NOW(6), INTERVAL 30 HOUR), NULL, DATE_SUB(NOW(6), INTERVAL 30 HOUR), NOW(6), 0),
  (103, 'TASK-103', '社团招新海报设计，今晚给初稿', '社团招新海报设计，今晚给初稿。请按约定时间完成，并保留沟通记录与交付凭证。', 'DESIGN', 'C', 220, 'CASH',
   '线上', DATE_ADD(NOW(6), INTERVAL 3 DAY), '按任务描述完成，经委托人验收通过。', '提交截图、文件或文字说明作为履约凭证。', NULL,
   'PENDING_REVIEW', 2, '星野委托人', NULL, NULL, 0, 0, 'REVIEW', 72, '包含“今晚必须交付”等紧急压迫表达，建议管理员确认交付范围是否清晰。', '交付时限,外部素材版权', NULL, NULL, NULL, DATE_SUB(NOW(6), INTERVAL 31 HOUR), NOW(6), 0),
  (104, 'TASK-104', '实验报告 LaTeX 排版修复', '实验报告 LaTeX 排版修复。请按约定时间完成，并保留沟通记录与交付凭证。', 'COPYWRITING', 'D', 60, 'CASH',
   '线上 / 校内', DATE_ADD(NOW(6), INTERVAL 4 DAY), '按任务描述完成，经委托人验收通过。', '提交截图、文件或文字说明作为履约凭证。', NULL,
   'IN_PROGRESS', 2, '星野委托人', NULL, 3, 2, 94, 'PASS', 18, '内容安全扫描通过，未命中高风险规则。', '正常委托', NULL, DATE_SUB(NOW(6), INTERVAL 32 HOUR), NULL, DATE_SUB(NOW(6), INTERVAL 32 HOUR), NOW(6), 0),
  (105, 'TASK-105', '活动现场拍照整理成云盘', '活动现场拍照整理成云盘。请按约定时间完成，并保留沟通记录与交付凭证。', 'ACTIVITY', 'C', 150, 'CASH',
   '线上 / 校内', DATE_ADD(NOW(6), INTERVAL 4 DAY), '按任务描述完成，经委托人验收通过。', '提交截图、文件或文字说明作为履约凭证。', NULL,
   'WAIT_CONFIRM', 2, '星野委托人', NULL, 3, 3, 121, 'PASS', 18, '内容安全扫描通过，未命中高风险规则。', '正常委托', NULL, DATE_SUB(NOW(6), INTERVAL 33 HOUR), NULL, DATE_SUB(NOW(6), INTERVAL 33 HOUR), NOW(6), 0),
  (106, 'TASK-106', '公众号推文润色与标题优化', '公众号推文润色与标题优化。请按约定时间完成，并保留沟通记录与交付凭证。', 'COPYWRITING', 'B', 80, 'CASH',
   '线上 / 校内', DATE_ADD(NOW(6), INTERVAL 4 DAY), '按任务描述完成，经委托人验收通过。', '提交截图、文件或文字说明作为履约凭证。', NULL,
   'COMPLETED', 2, '星野委托人', NULL, 3, 1, 210, 'PASS', 18, '内容安全扫描通过，未命中高风险规则。', '正常委托', NULL, DATE_SUB(NOW(6), INTERVAL 34 HOUR), NULL, DATE_SUB(NOW(6), INTERVAL 34 HOUR), NOW(6), 0),
  (107, 'TASK-107', '毕业视频字幕校对，双方对质量有争议', '毕业视频字幕校对，双方对质量有争议。请按约定时间完成，并保留沟通记录与交付凭证。', 'ONLINE', 'A', 260, 'CASH',
   '线上 / 校内', DATE_ADD(NOW(6), INTERVAL 4 DAY), '按任务描述完成，经委托人验收通过。', '提交截图、文件或文字说明作为履约凭证。', NULL,
   'COURT_REVIEW', 2, '星野委托人', NULL, 3, 2, 268, 'REVIEW', 64, '任务已进入小法庭，相关陈述和证据需继续经过安全扫描。', '争议案件', NULL, DATE_SUB(NOW(6), INTERVAL 35 HOUR), NULL, DATE_SUB(NOW(6), INTERVAL 35 HOUR), NOW(6), 0),
  (108, 'TASK-108', '维修社团展台灯带接触不良', '维修社团展台灯带接触不良。请按约定时间完成，并保留沟通记录与交付凭证。', 'REPAIR', 'A', 90, 'CASH',
   '学生活动中心', DATE_ADD(NOW(6), INTERVAL 1 DAY), '按任务描述完成，经委托人验收通过。', '提交截图、文件或文字说明作为履约凭证。', '/src/assets/task-covers/light-strip-repair.png',
   'PUBLISHED', 4, '安比猎人', NULL, NULL, 0, 57, 'PASS', 18, '内容安全扫描通过，未命中高风险规则。', '正常委托', NULL, DATE_SUB(NOW(6), INTERVAL 36 HOUR), NULL, DATE_SUB(NOW(6), INTERVAL 36 HOUR), NOW(6), 0),
  (109, 'TASK-109', '疑似违规：代写整篇课程论文', '疑似违规：代写整篇课程论文。请按约定时间完成，并保留沟通记录与交付凭证。', 'COPYWRITING', 'S', 300, 'CASH',
   '线上', DATE_ADD(NOW(6), INTERVAL 5 DAY), '按任务描述完成，经委托人验收通过。', '提交截图、文件或文字说明作为履约凭证。', NULL,
   'PENDING_REVIEW', 6, '未认证新人', NULL, NULL, 0, 0, 'BLOCKED', 96, '疑似学术不端：请求代写完整课程论文，应驳回或要求修改为合规辅导。', '学术诚信,高风险交易', NULL, NULL, NULL, DATE_SUB(NOW(6), INTERVAL 37 HOUR), NOW(6), 0);

INSERT INTO bb_marketplace.mkt_task_application
  (id, task_id, task_title, hunter_id, hunter_name, hunter_avatar, hunter_level,
   hunter_title, hunter_reputation, publisher_id, apply_message, expected_finish_time,
   status, accepted_at, cancelled_at, reject_reason, created_at, updated_at)
VALUES
  (201, 101, '帮我取南门咖啡并送到图书馆三楼', 4, '安比猎人', NULL, 3, '银牌猎人', 875, 2, '我刚好在南门，20 分钟内送到。', DATE_ADD(NOW(6), INTERVAL 2 DAY), 'APPLIED',  NULL, NULL, NULL, DATE_SUB(NOW(6), INTERVAL 9 HOUR),  NOW(6)),
  (202, 102, '高数期末突击辅导，两小时讲清楚重点', 3, '铃音猎人', NULL, 4, '金牌猎人', 920, 2, '我可以用历年题串讲重点，并给你整理一页公式清单。', DATE_ADD(NOW(6), INTERVAL 2 DAY), 'APPLIED',  NULL, NULL, NULL, DATE_SUB(NOW(6), INTERVAL 10 HOUR), NOW(6)),
  (203, 104, '实验报告 LaTeX 排版修复',          3, '铃音猎人', NULL, 4, '金牌猎人', 920, 2, '已承接，正在修模板。', DATE_ADD(NOW(6), INTERVAL 2 DAY), 'ACCEPTED', DATE_SUB(NOW(6), INTERVAL 48 HOUR), NULL, NULL, DATE_SUB(NOW(6), INTERVAL 11 HOUR), NOW(6)),
  (204, 105, '活动现场拍照整理成云盘',          3, '铃音猎人', NULL, 4, '金牌猎人', 920, 2, '有活动摄影经验，可以当晚整理交付。', DATE_ADD(NOW(6), INTERVAL 2 DAY), 'ACCEPTED', DATE_SUB(NOW(6), INTERVAL 48 HOUR), NULL, NULL, DATE_SUB(NOW(6), INTERVAL 12 HOUR), NOW(6)),
  (205, 107, '毕业视频字幕校对，双方对质量有争议', 3, '铃音猎人', NULL, 4, '金牌猎人', 920, 2, '字幕校对完成但委托方要求无限次返工。', DATE_ADD(NOW(6), INTERVAL 2 DAY), 'ACCEPTED', DATE_SUB(NOW(6), INTERVAL 48 HOUR), NULL, NULL, DATE_SUB(NOW(6), INTERVAL 13 HOUR), NOW(6));

INSERT INTO bb_marketplace.mkt_task_contract
  (id, contract_no, task_id, task_title, application_id, publisher_id, publisher_name,
   publisher_avatar, hunter_id, hunter_name, hunter_avatar, bounty_amount, bounty_type,
   status, completion_standard, evidence_requirement, reviewed_by_publisher,
   reviewed_by_hunter, cancel_reason, accepted_at, submitted_at, completed_at,
   created_at, updated_at, version)
VALUES
  (301, 'BB-2026-0301', 104, '实验报告 LaTeX 排版修复', 203, 2, '星野委托人', NULL, 3, '铃音猎人', NULL, 60,  'CASH', 'IN_PROGRESS',  '按任务描述完成，经委托人验收通过。', '提交截图、文件或文字说明作为履约凭证。', FALSE, FALSE, NULL, DATE_SUB(NOW(6), INTERVAL 48 HOUR), NULL,                                  NULL,                                  DATE_SUB(NOW(6), INTERVAL 48 HOUR), NOW(6), 0),
  (302, 'BB-2026-0302', 105, '活动现场拍照整理成云盘', 204, 2, '星野委托人', NULL, 3, '铃音猎人', NULL, 150, 'CASH', 'WAIT_CONFIRM', '按任务描述完成，经委托人验收通过。', '提交截图、文件或文字说明作为履约凭证。', FALSE, FALSE, NULL, DATE_SUB(NOW(6), INTERVAL 48 HOUR), DATE_SUB(NOW(6), INTERVAL 4 HOUR),  NULL,                                  DATE_SUB(NOW(6), INTERVAL 48 HOUR), NOW(6), 0),
  (303, 'BB-2026-0303', 106, '公众号推文润色与标题优化', NULL, 2, '星野委托人', NULL, 3, '铃音猎人', NULL, 80,  'CASH', 'COMPLETED',    '按任务描述完成，经委托人验收通过。', '提交截图、文件或文字说明作为履约凭证。', FALSE, TRUE,  NULL, DATE_SUB(NOW(6), INTERVAL 48 HOUR), DATE_SUB(NOW(6), INTERVAL 60 HOUR), DATE_SUB(NOW(6), INTERVAL 54 HOUR), DATE_SUB(NOW(6), INTERVAL 48 HOUR), NOW(6), 0),
  (304, 'BB-2026-0304', 107, '毕业视频字幕校对，双方对质量有争议', 205, 2, '星野委托人', NULL, 3, '铃音猎人', NULL, 260, 'CASH', 'DISPUTED',     '按任务描述完成，经委托人验收通过。', '提交截图、文件或文字说明作为履约凭证。', FALSE, FALSE, NULL, DATE_SUB(NOW(6), INTERVAL 48 HOUR), DATE_SUB(NOW(6), INTERVAL 30 HOUR), NULL,                                  DATE_SUB(NOW(6), INTERVAL 48 HOUR), NOW(6), 0);

UPDATE bb_marketplace.mkt_task_contract
SET completion_standard = '按任务描述完成，经委托人验收通过。'
WHERE id IN (301,302,303,304) AND completion_standard IS NULL;

INSERT INTO bb_marketplace.mkt_task_evidence
  (id, contract_id, task_id, submitter_id, submitter_name, type, file_url, content, created_at)
VALUES
  (501, 301, 104, 3, '铃音猎人', 'TEXT',  NULL,                         '已完成模板结构修正，等待补图表编号。', DATE_SUB(NOW(6), INTERVAL 33 HOUR)),
  (502, 302, 105, 3, '铃音猎人', 'IMAGE', '/mock/images/activity.svg',   '活动照片已按场景分组，附样张。',       DATE_SUB(NOW(6), INTERVAL 34 HOUR)),
  (503, 304, 107, 3, '铃音猎人', 'TEXT',  NULL,                         '字幕文件已按约定交付，返工要求超出原范围。', DATE_SUB(NOW(6), INTERVAL 35 HOUR));

INSERT INTO bb_marketplace.mkt_task_favorite (id, user_id, task_id, created_at) VALUES
  (1, 3, 102, DATE_SUB(NOW(6), INTERVAL 6 HOUR)),
  (2, 2, 108, DATE_SUB(NOW(6), INTERVAL 5 HOUR));

INSERT INTO bb_marketplace.mkt_task_history
  (id, user_id, task_id, view_count, last_viewed_at, created_at)
VALUES
  (1, 3, 107, 1, DATE_SUB(NOW(6), INTERVAL 3 HOUR), DATE_SUB(NOW(6), INTERVAL 3 HOUR)),
  (2, 3, 102, 1, DATE_SUB(NOW(6), INTERVAL 2 HOUR), DATE_SUB(NOW(6), INTERVAL 2 HOUR)),
  (3, 3, 101, 1, DATE_SUB(NOW(6), INTERVAL 1 HOUR), DATE_SUB(NOW(6), INTERVAL 1 HOUR)),
  (4, 2, 101, 1, DATE_SUB(NOW(6), INTERVAL 4 HOUR), DATE_SUB(NOW(6), INTERVAL 4 HOUR)),
  (5, 2, 103, 1, DATE_SUB(NOW(6), INTERVAL 3 HOUR), DATE_SUB(NOW(6), INTERVAL 3 HOUR)),
  (6, 2, 107, 1, DATE_SUB(NOW(6), INTERVAL 2 HOUR), DATE_SUB(NOW(6), INTERVAL 2 HOUR));

-- ---------------------------------------------------------------------
-- Reputation
-- ---------------------------------------------------------------------
DELETE FROM bb_reputation.rep_review WHERE id IN (601) OR contract_id IN (303);
DELETE FROM bb_reputation.rep_credit_log WHERE id IN (1,2,3,1001,1002,1003);
DELETE FROM bb_reputation.rep_hunter_stats WHERE user_id IN (2,3,4,5);

INSERT INTO bb_reputation.rep_hunter_stats
  (user_id, nickname, avatar_url, level, title, xp, reputation,
   completed_task_count, positive_review_count, total_review_count,
   on_time_count, arbitration_accepted_count, badges, updated_at)
VALUES
  (3, '铃音猎人',   NULL, 4, '金牌猎人', 760, 920, 12, 11, 12, 11, 2, 'ON_TIME,GOOD_COMMUNICATION,COURT_JUROR', NOW(6)),
  (5, '陪审员零号', NULL, 3, '银牌猎人', 500, 890,  6,  5,  6,  5, 3, 'COURT_JUROR,GOOD_COMMUNICATION', NOW(6)),
  (4, '安比猎人',   NULL, 3, '银牌猎人', 420, 875,  5,  4,  5,  4, 0, 'ON_TIME,GOOD_COMMUNICATION', NOW(6)),
  (2, '星野委托人', NULL, 2, '铜牌猎人', 260, 760,  1,  1,  1,  1, 0, 'GOOD_COMMUNICATION', NOW(6));

INSERT INTO bb_reputation.rep_review
  (id, contract_id, task_id, task_title, reviewer_id, reviewer_name, reviewer_avatar,
   reviewee_id, reviewee_name, role, rating, tags, content, created_at)
VALUES
  (601, 303, 106, '公众号推文润色与标题优化', 3, '铃音猎人', NULL, 2, '星野委托人',
   'HUNTER_TO_PUBLISHER', 5, '准时,沟通清楚', '沟通清楚，验收很爽快。', DATE_SUB(NOW(6), INTERVAL 1 HOUR));

INSERT INTO bb_reputation.rep_credit_log
  (id, user_id, delta, before_score, after_score, source_type, source_id, reason, created_at)
VALUES
  (1001, 3,  12, 908, 920, 'CONTRACT_COMPLETE', 303, '完成公众号推文润色任务', DATE_SUB(NOW(6), INTERVAL 11 HOUR)),
  (1002, 3,  -6, 914, 908, 'COURT_CASE',        401, '质量争议进入小法庭，待裁决', DATE_SUB(NOW(6), INTERVAL 10 HOUR)),
  (1003, 2,   4, 756, 760, 'REVIEW',            303, '作为委托人完成验收与评价', DATE_SUB(NOW(6), INTERVAL 9 HOUR));

-- ---------------------------------------------------------------------
-- Court
-- ---------------------------------------------------------------------
DELETE FROM bb_court.court_ruling WHERE case_id = 401;
DELETE FROM bb_court.court_vote WHERE case_id = 401 OR id IN (901,902);
DELETE FROM bb_court.court_evidence WHERE case_id = 401 OR id IN (801,802);
DELETE FROM bb_court.court_statement WHERE case_id = 401 OR id IN (701,702);
DELETE FROM bb_court.court_precedent WHERE case_id IN (399,401) OR id IN (1600);
DELETE FROM bb_court.court_case WHERE id = 401 OR contract_id = 304;

INSERT INTO bb_court.court_case
  (id, case_no, task_id, task_title, contract_id, case_title, type, status,
   plaintiff_id, plaintiff_name, defendant_id, defendant_name, initial_statement,
   summary, ai_summary, ai_evidence_analysis, ai_roast, created_at, updated_at, ruled_at)
VALUES
  (401, 'COURT-2026-0401', 107, '毕业视频字幕校对，双方对质量有争议', 304, '字幕校对交付范围争议',
   'QUALITY_DISPUTE', 'VOTING', 2, '星野委托人', 3, '铃音猎人',
   '交付的字幕仍有错别字，我认为不应全额结算。',
   '双方围绕交付范围和返修次数存在分歧。',
   '委托方关注错别字残留，猎人方主张额外返工已超出原约定。建议重点核验原始完成标准、交付版本和返修沟通记录。',
   '当前证据显示猎人有交付记录，但质量是否达标仍需结合原始需求逐项核对。',
   '这不是谁嗓门大谁赢，字幕错一个字也得看合同有没有写“逐帧无尘”。',
   DATE_SUB(NOW(6), INTERVAL 22 HOUR), NOW(6), NULL);

INSERT INTO bb_court.court_statement
  (id, case_id, user_id, user_name, user_avatar, role, content, created_at)
VALUES
  (701, 401, 2, '星野委托人', NULL, 'PLAINTIFF', '交付文件仍有 12 处错别字，我要求扣减部分赏金。', DATE_SUB(NOW(6), INTERVAL 19 HOUR)),
  (702, 401, 3, '铃音猎人',   NULL, 'DEFENDANT', '已完成约定的两轮修改，后续要求属于新增范围。', DATE_SUB(NOW(6), INTERVAL 18 HOUR));

INSERT INTO bb_court.court_evidence
  (id, case_id, submitter_id, submitter_name, type, file_url, content, created_at)
VALUES
  (801, 401, 2, '星野委托人', 'TEXT',  NULL,                       '错别字位置清单：00:32、01:18、03:04 等。', DATE_SUB(NOW(6), INTERVAL 9 HOUR)),
  (802, 401, 3, '铃音猎人',   'IMAGE', '/mock/images/evidence.svg', '两轮返修完成截图。', DATE_SUB(NOW(6), INTERVAL 8 HOUR));

INSERT INTO bb_court.court_vote
  (id, case_id, voter_id, voter_name, vote_option, weight, reason, is_adopted, created_at)
VALUES
  (901, 401, 4, '安比猎人',   'SUPPORT_HUNTER',        1, '原需求没有约定无限返修。', FALSE, DATE_SUB(NOW(6), INTERVAL 7 HOUR)),
  (902, 401, 5, '陪审员零号', 'INSUFFICIENT_EVIDENCE', 1, '需要看到原始需求单。',     FALSE, DATE_SUB(NOW(6), INTERVAL 6 HOUR));

INSERT INTO bb_court.court_precedent
  (id, case_id, title, summary, ruling_result, tags, created_at)
VALUES
  (1600, 399, '跑腿任务超时但已送达的部分结算',
   '猎人实际完成核心交付但超时，裁定释放 60% 赏金并扣减少量信誉。',
   'PARTIAL_HUNTER', '超时,部分履约', DATE_SUB(NOW(6), INTERVAL 240 HOUR));

-- ---------------------------------------------------------------------
-- Messages / admin ops
-- ---------------------------------------------------------------------
DELETE FROM bb_message.message WHERE id IN (1101,1102,1103,1104);
INSERT INTO bb_message.message
  (id, user_id, type, title, content, is_read, related_id, created_at)
VALUES
  (1101, 2, 'APPLICATION', '新的接单申请', '安比猎人申请了你的咖啡跑腿委托。', FALSE, 101, DATE_SUB(NOW(6), INTERVAL 21 HOUR)),
  (1102, 3, 'CONTRACT',    '契约待提交',   '实验报告 LaTeX 排版修复正在履约中。', FALSE, 301, DATE_SUB(NOW(6), INTERVAL 22 HOUR)),
  (1103, 3, 'COURT',       '案件进入投票', '字幕校对争议已进入陪审团投票阶段。', FALSE, 401, DATE_SUB(NOW(6), INTERVAL 23 HOUR)),
  (1104, 1, 'VIOLATION',   '内容安全拦截', '任务 #109 疑似学术不端，请审核处理。', FALSE, 109, DATE_SUB(NOW(6), INTERVAL 24 HOUR));

DELETE FROM bb_admin_ops.ops_audit_log WHERE id IN (1201,1202,1203);
INSERT INTO bb_admin_ops.ops_audit_log
  (id, operator_id, operator_name, action, target_type, target_id, detail, created_at)
VALUES
  (1201, 1, '管理员', 'TASK_REVIEW_QUEUE', 'TASK',       103, '系统将任务 #103 标记为待人工复核', DATE_SUB(NOW(6), INTERVAL 41 HOUR)),
  (1202, 1, '管理员', 'CONTENT_BLOCKED',   'TASK',       109, '内容安全命中：学术诚信', DATE_SUB(NOW(6), INTERVAL 42 HOUR)),
  (1203, 1, '管理员', 'COURT_AI_SUMMARY',  'COURT_CASE', 401, 'AI 书记官生成案件摘要', DATE_SUB(NOW(6), INTERVAL 43 HOUR));

INSERT INTO bb_admin_ops.ops_config
  (id, task_review_mode, min_auto_pass_safety_score, max_auto_block_safety_score,
   ai_safety_enabled, ai_output_watermark, banned_keywords, file_max_size_mb,
   allowed_file_types, jury_min_reputation, jury_min_completed_tasks, vote_quorum,
   dispute_auto_escalation_hours, updated_at)
VALUES
  (1, 'HYBRID', 45, 90, TRUE, TRUE, '代写论文,买卖账号,私下转账,辱骂威胁',
   8, 'image/png,image/jpeg,image/webp,application/pdf', 750, 3, 5, 24, DATE_SUB(NOW(6), INTERVAL 1 HOUR))
ON DUPLICATE KEY UPDATE
  task_review_mode = VALUES(task_review_mode),
  min_auto_pass_safety_score = VALUES(min_auto_pass_safety_score),
  max_auto_block_safety_score = VALUES(max_auto_block_safety_score),
  ai_safety_enabled = VALUES(ai_safety_enabled),
  ai_output_watermark = VALUES(ai_output_watermark),
  banned_keywords = VALUES(banned_keywords),
  file_max_size_mb = VALUES(file_max_size_mb),
  allowed_file_types = VALUES(allowed_file_types),
  jury_min_reputation = VALUES(jury_min_reputation),
  jury_min_completed_tasks = VALUES(jury_min_completed_tasks),
  vote_quorum = VALUES(vote_quorum),
  dispute_auto_escalation_hours = VALUES(dispute_auto_escalation_hours),
  updated_at = VALUES(updated_at);

COMMIT;

ALTER TABLE bb_iam.iam_user AUTO_INCREMENT = 8;
ALTER TABLE bb_iam.iam_certification AUTO_INCREMENT = 1401;
ALTER TABLE bb_message.message AUTO_INCREMENT = 1105;
ALTER TABLE bb_admin_ops.ops_audit_log AUTO_INCREMENT = 1204;
ALTER TABLE bb_court.court_statement AUTO_INCREMENT = 703;
ALTER TABLE bb_court.court_evidence AUTO_INCREMENT = 803;
ALTER TABLE bb_court.court_vote AUTO_INCREMENT = 903;
ALTER TABLE bb_court.court_precedent AUTO_INCREMENT = 1601;

SET FOREIGN_KEY_CHECKS = 1;
