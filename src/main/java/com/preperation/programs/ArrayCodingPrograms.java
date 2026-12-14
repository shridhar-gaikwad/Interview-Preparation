package com.preperation.programs;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ArrayCodingPrograms {

    public static void reverseCharArray(char[] arr) {
        int left = 0, right = arr.length - 1;
        while(left < right){
            char temp = arr[left];
            arr[left++] = arr[right];
            arr[right--] = temp;
        }
        System.out.println(Arrays.toString(arr));
    }

    public static void splitArray(int[] arr, int threshold) {
        // Implementation for stable threshold-based array split. Avoiding Streams, Collections and sorting helpers
        int leftCounter = 0;
        int rightCounter = arr.length - 1;
        int[] revisedArr = new int[arr.length];
        for (int j : arr) {
            if (j >= threshold)
                revisedArr[rightCounter--] = j;
            else
                revisedArr[leftCounter++] = j;
        }
        System.out.println(Arrays.toString(revisedArr));

//        using stream
        int[] revisedArr1 = Arrays.stream(arr)
        .sorted()
        .toArray();
        System.out.println(Arrays.toString(revisedArr1));
    }

    public static void permuteLetterCase(String str) {
//        Generate all possible combinations by changing each letter to uppercase or lowercase. Numbers must remain unchanged.
        List<String> result = new ArrayList<>();
        if(str == null || str.isEmpty()) {
            System.out.println(str);
            return;
        }
        backtrack(str.toCharArray(), 0, result);
        System.out.println(result);
    }

    public static void backtrack(char[] chars, int index, List<String> result) {
        if (index == chars.length) {
            result.add(new String(chars));
            return;
        }
        // Branch 1: keep current character as-is (always valid; digits stay unchanged)
        backtrack(chars, index + 1, result);
        // Branch 2: if it's a letter, toggle case and explore
        if (Character.isLetter(chars[index])) {
            char original = chars[index];
            chars[index] = Character.isLowerCase(original)
                    ? Character.toUpperCase(original)
                    : Character.toLowerCase(original);
            backtrack(chars, index + 1, result);
            chars[index] = original; // restore state
        }
    }
}
