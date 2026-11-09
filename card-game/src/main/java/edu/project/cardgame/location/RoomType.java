package edu.project.cardgame.location;

public enum RoomType {
    NORMAL_ENEMY("Normal enemy"), CHEST("Chest room"), REST("Rest room"), BOSS("Boss room");
    private final String label;
    RoomType(String label) { this.label = label; }
    public String getLabel() { return label; }
}
