
class MatchPlayer {
  static int currentWrongShowPoints = 50;

  final String name;
  final List<String?> scores; // 10 rounds

  MatchPlayer({required this.name, required this.scores});

  int get totalScore {
    int total = 0;
    for (var s in scores) {
      if (s == null || s.trim().isEmpty) continue;
      String upper = s.trim().toUpperCase();
      if (upper == 'S') {
        total += 0;
      } else if (upper == 'WS') {
        total += currentWrongShowPoints;
      } else {
        total += int.tryParse(s) ?? 0;
      }
    }
    return total;
  }

  Map<String, dynamic> toJson() => {
    'name': name,
    'scores': scores,
  };

  factory MatchPlayer.fromJson(Map<String, dynamic> json) {
    return MatchPlayer(
      name: json['name'],
      scores: (json['scores'] as List).map((e) => e?.toString()).toList(),
    );
  }
}

class GameMatch {
  final String id;
  final String gameName;
  final int targetScore;
  final int wrongShowPoints;
  final DateTime date;
  final List<MatchPlayer> players;
  final bool isFinished;
  final String? winnerName;

  GameMatch({
    required this.id,
    required this.gameName,
    required this.targetScore,
    this.wrongShowPoints = 50,
    required this.date,
    required this.players,
    this.isFinished = false,
    this.winnerName,
  });

  Map<String, dynamic> toJson() => {
    'id': id,
    'gameName': gameName,
    'targetScore': targetScore,
    'wrongShowPoints': wrongShowPoints,
    'date': date.toIso8601String(),
    'players': players.map((p) => p.toJson()).toList(),
    'isFinished': isFinished,
    'winnerName': winnerName,
  };

  factory GameMatch.fromJson(Map<String, dynamic> json) {
    return GameMatch(
      id: json['id'],
      gameName: json['gameName'],
      targetScore: json['targetScore'],
      wrongShowPoints: json['wrongShowPoints'] ?? 50,
      date: DateTime.parse(json['date']),
      players: (json['players'] as List).map((p) => MatchPlayer.fromJson(p)).toList(),
      isFinished: json['isFinished'] ?? false,
      winnerName: json['winnerName'],
    );
  }
}
