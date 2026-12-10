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
