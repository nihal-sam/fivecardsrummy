import 'dart:convert';
import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';
import '../models/match_model.dart';

class StorageHelper {
  static const String matchesKey = 'saved_matches';

  static Future<void> saveMatch(GameMatch match) async {
    try {
      final prefs = await SharedPreferences.getInstance();
      List<String> savedList = prefs.getStringList(matchesKey) ?? [];
      
      int index = savedList.indexWhere((jsonStr) {
        final map = jsonDecode(jsonStr);
        return map['id'] == match.id;
      });

      if (index != -1) {
        savedList[index] = jsonEncode(match.toJson());
      } else {
        savedList.add(jsonEncode(match.toJson()));
      }

      await prefs.setStringList(matchesKey, savedList);
    } catch (e) {
      debugPrint('Error saving match: $e');
    }
  }

  static Future<List<GameMatch>> getMatches(String gameName) async {
    try {
      final prefs = await SharedPreferences.getInstance();
      List<String> savedList = prefs.getStringList(matchesKey) ?? [];
      
      List<GameMatch> allMatches = savedList
          .map((str) => GameMatch.fromJson(jsonDecode(str)))
          .toList();

      return allMatches.where((m) => m.gameName == gameName).toList();
    } catch (e) {
      debugPrint('Error loading matches: $e');
      return [];
    }
  }

  static Future<void> deleteMatch(String id) async {
    try {
      final prefs = await SharedPreferences.getInstance();
      List<String> savedList = prefs.getStringList(matchesKey) ?? [];
      
      savedList.removeWhere((jsonStr) {
        final map = jsonDecode(jsonStr);
        return map['id'] == id;
      });

      await prefs.setStringList(matchesKey, savedList);
    } catch (e) {
      debugPrint('Error deleting match: $e');
    }
  }
}
