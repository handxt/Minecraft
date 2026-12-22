package com.handxt.hxblockercmd.util;

public final class SmallCapsUtil {

    private static final String NORMAL = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String SMALL = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀѕᴛᴜᴠᴡxʏᴢᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀѕᴛᴜᴠᴡxʏᴢ";

    private SmallCapsUtil() {
    }

    public static String convert(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }

        StringBuilder builder = new StringBuilder(text.length());

        for (char character : text.toCharArray()) {
            int index = NORMAL.indexOf(character);

            if (index == -1) {
                builder.append(character);
                continue;
            }

            builder.append(SMALL.charAt(index));
        }

        return builder.toString();
    }
}