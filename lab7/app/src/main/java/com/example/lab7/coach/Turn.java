package com.example.lab7.coach;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "dialog")
public class Turn {
    @PrimaryKey(autoGenerate = true) public long id;
    public String question;
    public String answer;
    public long createdAt;
    @androidx.room.ColumnInfo(defaultValue = "0")
    public boolean offline;

    public Turn(String question, String answer, long createdAt) {
        this.question = question;
        this.answer = answer;
        this.createdAt = createdAt;
    }
}
