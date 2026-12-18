package common;

/** 방마다 하나씩 공유하는 바탕. */
public enum BoardBackground {
    PLAIN("무지"), RULED("줄노트"), GRID("모눈종이"), DOTS("도트"), CHALK("칠판");

    public final String label;
    BoardBackground(String label) { this.label = label; }
}
