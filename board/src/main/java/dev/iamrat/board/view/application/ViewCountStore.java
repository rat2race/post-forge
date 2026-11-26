package dev.iamrat.board.view.application;

public interface ViewCountStore {

    boolean markViewedIfAbsent(Long postId, Long accountId);
}
