CREATE TABLE IF NOT EXISTS `system_user` (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(128) NOT NULL,
    password CHAR(64) NOT NULL,
    salt VARCHAR(128),
    level INT NOT NULL DEFAULT 0,
    create_time DATETIME,
    UNIQUE KEY uk_system_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS system_file (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    file_uuid CHAR(32) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_path VARCHAR(512) NOT NULL,
    file_size BIGINT NOT NULL,
    file_md5 CHAR(32) NOT NULL,
    create_uid INT,
    create_time DATETIME,
    UNIQUE KEY uk_system_file_uuid (file_uuid),
    KEY idx_system_file_md5_size (file_md5, file_size)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS blog_info (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    gid INT,
    pid INT,
    `order` INT NOT NULL DEFAULT 2147483647,
    title VARCHAR(255) NOT NULL,
    markdown LONGTEXT,
    html LONGTEXT,
    level INT NOT NULL DEFAULT 0,
    del BOOLEAN NOT NULL DEFAULT 0,
    create_time BIGINT COMMENT 'FastjsonTypeHandler 序列化的毫秒时间戳',
    update_uid INT,
    update_time DATETIME,
    KEY idx_blog_info_subject (pid, del, level),
    KEY idx_blog_info_tree (gid, del, pid, `order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS blog_history (
    id INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    bid INT NOT NULL,
    title VARCHAR(255) NOT NULL,
    markdown LONGTEXT,
    create_uid INT,
    create_time DATETIME,
    KEY idx_blog_history_bid (bid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS aio_message (
    id BIGINT NOT NULL PRIMARY KEY,
    type VARCHAR(32),
    info JSON,
    create_uid BIGINT,
    create_time DATETIME,
    update_uid BIGINT,
    update_time DATETIME
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS aio_message_user (
    user_id BIGINT NOT NULL,
    message_id BIGINT NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, message_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS aio_message_unread (
    user_id BIGINT NOT NULL,
    type VARCHAR(32) NOT NULL,
    `count` INT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sso_project (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    app_key VARCHAR(128) COLLATE utf8mb4_bin NOT NULL,
    app_secret VARCHAR(255) NOT NULL,
    redirect_uris JSON,
    enabled BOOLEAN NOT NULL DEFAULT 1,
    default_allow_login BOOLEAN NOT NULL DEFAULT 0,
    create_uid BIGINT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_uid BIGINT,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_sso_project_app_key (app_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sso_user (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(128) NOT NULL,
    password VARCHAR(255) NOT NULL COMMENT '仅限本地 Demo，明文密码',
    nickname VARCHAR(128) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT 1,
    create_uid BIGINT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_uid BIGINT,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_sso_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sso_user_project_link (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY COMMENT 'openId',
    user_id BIGINT NOT NULL,
    project_id BIGINT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT 1,
    create_uid BIGINT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_uid BIGINT,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_sso_user_project (user_id, project_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
