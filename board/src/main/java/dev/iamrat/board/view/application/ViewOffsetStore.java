package dev.iamrat.board.view.application;

public interface ViewOffsetStore {

    // 파티션에서 다음에 반영할 오프셋을 읽고, 트랜잭션이 끝날 때까지 그 행을 잠근다. 처음 보는 파티션이면 0이다.
    long lockNextOffset(int partition);

    void saveNextOffset(int partition, long nextOffset);
}
