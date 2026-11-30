package dev.iamrat.board.view.infrastructure.persistence;

import dev.iamrat.board.view.application.ViewOffsetStore;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ViewOffsetJdbcRepository implements ViewOffsetStore {

    private final JdbcTemplate jdbcTemplate;

    // 행이 없을 때 읽기만 하면 잠글 것이 없어, 같은 파티션을 받은 두 소비자가 함께 지나간다. 행을 먼저 만들고 잠근다.
    @Override
    public long lockNextOffset(int partition) {
        jdbcTemplate.update("""
            INSERT INTO post_view_offsets (kafka_partition, next_offset) VALUES (?, 0)
            ON CONFLICT (kafka_partition) DO NOTHING
            """, partition);
        return jdbcTemplate.queryForObject(
            "SELECT next_offset FROM post_view_offsets WHERE kafka_partition = ? FOR UPDATE", Long.class, partition);
    }

    @Override
    public void saveNextOffset(int partition, long nextOffset) {
        jdbcTemplate.update("UPDATE post_view_offsets SET next_offset = ? WHERE kafka_partition = ?", nextOffset, partition);
    }
}
