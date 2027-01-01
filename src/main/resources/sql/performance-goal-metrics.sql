-- Manual MariaDB upgrade for a pre-existing, nullable PerformanceGoal.metric ENUM.
-- Run in the application schema before accepting the new goals. Append only missing
-- labels, keeping all prior ordinal positions. Never rebuild a table to do this.
SET @goal_ddl = (
    SELECT CONCAT(
        'ALTER TABLE `', TABLE_NAME, '` MODIFY COLUMN `metric` ',
        LEFT(COLUMN_TYPE, CHAR_LENGTH(COLUMN_TYPE) - 1),
        IF(LOCATE('''WORKOUT_TIME''', COLUMN_TYPE) = 0, ',''WORKOUT_TIME''', ''),
        IF(LOCATE('''SPEED''', COLUMN_TYPE) = 0, ',''SPEED''', ''),
        IF(LOCATE('''PACE''', COLUMN_TYPE) = 0, ',''PACE''', ''),
        IF(LOCATE('''TRAINING_DAYS''', COLUMN_TYPE) = 0, ',''TRAINING_DAYS''', ''),
        ') CHARACTER SET ', CHARACTER_SET_NAME, ' COLLATE ', COLLATION_NAME,
        ' NULL DEFAULT NULL, ALGORITHM=INSTANT, LOCK=NONE'
    )
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND LOWER(TABLE_NAME) IN ('performance_goal', 'performancegoal')
      AND COLUMN_NAME = 'metric' AND DATA_TYPE = 'enum'
      AND IS_NULLABLE = 'YES' AND (COLUMN_DEFAULT IS NULL OR COLUMN_DEFAULT = 'NULL')
      AND COLUMN_COMMENT = '' AND EXTRA = ''
      AND (LOCATE('''WORKOUT_TIME''', COLUMN_TYPE) = 0
        OR LOCATE('''SPEED''', COLUMN_TYPE) = 0
        OR LOCATE('''PACE''', COLUMN_TYPE) = 0
        OR LOCATE('''TRAINING_DAYS''', COLUMN_TYPE) = 0)
);
EXECUTE IMMEDIATE COALESCE(@goal_ddl, 'SELECT ''No eligible legacy goal metric column''');
SELECT TABLE_NAME, COLUMN_TYPE FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) IN ('performance_goal', 'performancegoal')
  AND COLUMN_NAME = 'metric';
