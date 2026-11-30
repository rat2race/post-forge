package dev.iamrat.board.view.application;

// 조회 이벤트 한 건. 파티션과 오프셋은 이미 반영한 이벤트를 다시 받았을 때 거르는 데 쓴다.
public record PostViewed(int partition, long offset, long postId) {
}
