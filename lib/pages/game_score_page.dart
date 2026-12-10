import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:confetti/confetti.dart';
import 'package:shimmer/shimmer.dart';
import 'package:audioplayers/audioplayers.dart';
import 'package:flutter_tts/flutter_tts.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'dart:math';
import '../models/match_model.dart';
import '../utils/storage_helper.dart';
import '../widgets/scoreboard_modal_content.dart';
import '../widgets/shimmer_background.dart';

// UI Wrapper for MatchPlayer that holds controllers
class UIPlayer {
  final MatchPlayer model;
  final List<TextEditingController> controllers;

  UIPlayer(this.model) : controllers = [] {
    for (var s in model.scores) {
      controllers.add(
        TextEditingController(text: s != null ? s.toString() : ''),
      );
    }
    _ensureMultipleOf5();
  }

  void _ensureMultipleOf5() {
    while (controllers.length % 5 != 0 || controllers.isEmpty) {
      model.scores.add(null);
      controllers.add(TextEditingController(text: ''));
    }
  }

  void ensureRoundExists(int roundIndex) {
    while (controllers.length <= roundIndex) {
      model.scores.add(null);
      controllers.add(TextEditingController(text: ''));
    }
    _ensureMultipleOf5();
  }

  void updateModelFromControllers() {
    for (int i = 0; i < controllers.length; i++) {
      final text = controllers[i].text.trim();
      model.scores[i] = text.isEmpty ? null : text;
    }
  }

  void dispose() {
    for (var c in controllers) {
      c.dispose();
    }
  }
}

class GameScorePage extends StatefulWidget {
  final GameMatch match;
  final int maxPlayers;

  const GameScorePage({
    super.key,
    required this.match,
    required this.maxPlayers,
  });
  @override
  State<GameScorePage> createState() => _GameScorePageState();
}

class _GameScorePageState extends State<GameScorePage> {
  final List<UIPlayer> _players = [];
  late ConfettiController _confettiController;
  final FlutterTts flutterTts = FlutterTts();
  bool _isSpeaking = false;
  AudioPlayer? _victoryAudioPlayer;
  bool _matchFinishedShown = false;
  bool _isRemoveMode = false;
  int _lastSortedRound = -1;
  late int _wrongShowPoints;

  final Set<String> _warnedOutKeys = {};

  @override
  void initState() {
    super.initState();
    flutterTts.setStartHandler(() {
      if (mounted) setState(() { _isSpeaking = true; });
    });
    flutterTts.setCompletionHandler(() {
      if (mounted) setState(() { _isSpeaking = false; });
    });
    flutterTts.setCancelHandler(() {
      if (mounted) setState(() { _isSpeaking = false; });
    });
    _wrongShowPoints = widget.match.wrongShowPoints;
    MatchPlayer.currentWrongShowPoints = _wrongShowPoints;
    for (var mp in widget.match.players) {
      var up = UIPlayer(mp);
      _players.add(up);
      if (up.model.totalScore >= widget.match.targetScore) {
        for (int i = 0; i < up.controllers.length; i++) {
          if (up.controllers[i].text.isNotEmpty) {
            _warnedOutKeys.add("${up.model.name}_$i");
          }
        }
      }
    }
    _confettiController = ConfettiController(
      duration: const Duration(seconds: 3),
    );
    _saveMatchData();
    _checkAndTriggerAutoFinish();
  }

  void _saveMatchData() {
    widget.match.players.clear();
    for (var up in _players) {
      up.updateModelFromControllers();
    }

    int currentRound = _getActiveEditableColumn();
    if (_isRoundComplete(currentRound)) {
      if (_lastSortedRound < currentRound) {
        _lastSortedRound = currentRound;
      }
    }

    for (var up in _players) {
      widget.match.players.add(up.model);
    }

    final matchToSave = GameMatch(
      id: widget.match.id,
      gameName: widget.match.gameName,
      targetScore: widget.match.targetScore,
      wrongShowPoints: _wrongShowPoints,
      date: widget.match.date,
      players: widget.match.players,
      isFinished: widget.match.isFinished,
      winnerName: widget.match.winnerName,
    );

    StorageHelper.saveMatch(matchToSave);
  }

  @override
  void dispose() {
    flutterTts.stop();
    _victoryAudioPlayer?.stop();
    _victoryAudioPlayer?.dispose();
    _confettiController.dispose();
    for (var p in _players) {
      p.dispose();
    }
    super.dispose();
  }

  void _checkAndTriggerAutoFinish() {
    int outCount = 0;
    for (var up in _players) {
      if (up.model.totalScore >= widget.match.targetScore) {
        outCount++;
      }
    }
    
    bool shouldFinish = widget.match.isFinished || 
                       (_players.length > 1 && outCount >= _players.length - 1);

    if (shouldFinish && !_matchFinishedShown) {
      Future.delayed(const Duration(milliseconds: 500), () {
        if (mounted && !_matchFinishedShown) {
          _finishMatch();
        }
      });
    }
  }

  Future<void> _finishMatch() async {
    if (_matchFinishedShown) return;
    _matchFinishedShown = true;
    _saveMatchData(); // Ensure latest scores are saved

    // Find winner (player with lowest score who is NOT out)
    MatchPlayer? winner;
    int lowestScore = 999999;

    for (var p in widget.match.players) {
      if (p.totalScore < widget.match.targetScore) {
        if (p.totalScore < lowestScore) {
          lowestScore = p.totalScore;
          winner = p;
        }
      }
    }

    final finishedMatch = GameMatch(
      id: widget.match.id,
      gameName: widget.match.gameName,
      targetScore: widget.match.targetScore,
      wrongShowPoints: _wrongShowPoints,
      date: widget.match.date,
      players: widget.match.players,
      isFinished: true,
      winnerName: winner?.name ?? 'No Winner',
    );

    StorageHelper.saveMatch(finishedMatch);

    if (winner != null) {
      _confettiController.play();
      _victoryAudioPlayer?.stop();
      _victoryAudioPlayer = AudioPlayer();
      
      final prefs = await SharedPreferences.getInstance();
      final selectedSongIndex = prefs.getInt('selected_victory_song') ?? 0;
      
      String file = 'victory_song.mp3';
      int startSec = 26;
      int durationSec = 20;
      
      if (selectedSongIndex == 1) {
        startSec = 99;
        durationSec = 16;
      } else if (selectedSongIndex == 2) {
        file = 'intro_audio.mp4';
        startSec = 0;
        durationSec = 15;
      }

      _victoryAudioPlayer?.play(AssetSource(file), position: Duration(seconds: startSec)).then((_) {
        _victoryAudioPlayer?.seek(Duration(seconds: startSec));
      });
      Future.delayed(Duration(seconds: durationSec), () {
        if (mounted) {
          _victoryAudioPlayer?.stop();
        }
      });
    }

    showDialog(
      context: context,
      barrierDismissible: false,
      builder: (context) => Stack(
        alignment: Alignment.center,
        children: [
          Dialog(
            backgroundColor: Colors.transparent,
            child: Container(
              padding: const EdgeInsets.all(24),
              decoration: BoxDecoration(
                color: const Color(0xFF1E293B),
                borderRadius: BorderRadius.circular(24),
                border: Border.all(color: const Color(0xFFFFD700), width: 2),
                boxShadow: [
                  BoxShadow(
                    color: const Color(0xFFFFD700).withOpacity(0.3),
                    blurRadius: 20,
                    spreadRadius: 2,
                  ),
                ],
              ),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  const Icon(
                    Icons.emoji_events,
                    color: Color(0xFFFFD700),
                    size: 64,
                  ),
                  const SizedBox(height: 16),
                  const Text(
                    'MATCH FINISHED',
                    style: TextStyle(
                      color: Colors.white,
                      fontSize: 24,
                      fontWeight: FontWeight.w900,
                      letterSpacing: 2.0,
                    ),
                  ),
                  const SizedBox(height: 24),
                  if (winner != null) ...[
                    const Text(
                      'WINNER IS',
                      style: TextStyle(
                        color: Colors.white54,
                        fontSize: 14,
                        letterSpacing: 1.5,
                      ),
                    ),
                    const SizedBox(height: 8),
                    Text(
                      winner.name.toUpperCase(),
                      style: const TextStyle(
                        color: Color(0xFFFFD700),
                        fontSize: 32,
                        fontWeight: FontWeight.bold,
                      ),
                    ),
                    const SizedBox(height: 8),
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 16,
                        vertical: 8,
                      ),
                      decoration: BoxDecoration(
                        color: const Color(0xFF0F172A),
                        borderRadius: BorderRadius.circular(12),
                      ),
                      child: Text(
                        'Score: $lowestScore',
                        style: const TextStyle(
                          color: Colors.white,
                          fontSize: 20,
                          fontWeight: FontWeight.w600,
                        ),
                      ),
                    ),
                  ] else ...[
                    const Text(
                      'EVERYONE ELIMINATED!',
                      style: TextStyle(
                        color: Colors.redAccent,
                        fontSize: 20,
                        fontWeight: FontWeight.bold,
                      ),
                    ),
                  ],
                  const SizedBox(height: 32),
                  SizedBox(
                    width: double.infinity,
                    child: ElevatedButton(
                      style: ElevatedButton.styleFrom(
                        backgroundColor: const Color(0xFFFFD700),
                        foregroundColor: const Color(0xFF0F172A),
                        padding: const EdgeInsets.symmetric(vertical: 16),
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(12),
                        ),
                        elevation: 5,
                      ),
                      onPressed: () {
                        _victoryAudioPlayer?.stop();
                        Navigator.pop(context); // close dialog
                        Navigator.pop(context); // exit page
                      },
                      child: const Text(
                        'BACK TO LOBBY',
                        style: TextStyle(
                          fontSize: 16,
                          fontWeight: FontWeight.bold,
                        ),
                      ),
                    ),
                  ),
                  const SizedBox(height: 12),
                  SizedBox(
                    width: double.infinity,
                    child: OutlinedButton(
                      style: OutlinedButton.styleFrom(
                        side: const BorderSide(color: Color(0xFFFFD700), width: 2),
                        foregroundColor: const Color(0xFFFFD700),
                        padding: const EdgeInsets.symmetric(vertical: 16),
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(12),
                        ),
                      ),
                      onPressed: () {
                        _victoryAudioPlayer?.stop();
                        Navigator.pop(context); // just close the dialog to view the score behind it
                      },
                      child: const Text(
                        'VIEW MATCH DETAILS',
                        style: TextStyle(
                          fontSize: 16,
                          fontWeight: FontWeight.bold,
                        ),
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
          // Confetti Animation bursting circularly from the center
          Align(
            alignment: Alignment.center,
            child: ConfettiWidget(
              confettiController: _confettiController,
              blastDirectionality: BlastDirectionality.explosive, // Circular perfect burst 360 degrees
              emissionFrequency: 0.05,
              numberOfParticles: 50,
              maxBlastForce: 100,
              minBlastForce: 50,
              gravity: 0.15,
              colors: const [
                Colors.green,
                Colors.blue,
                Colors.pink,
                Colors.orange,
                Color(0xFFFFD700), // Gold
                Colors.purple,
              ],
            ),
          ),
        ],
      ),
    );
  }

  void _showLeaderboardModal() {
    FocusManager.instance.primaryFocus?.unfocus();

    // Create a list for the modal, excluding players who are out.
    // The sorting is handled dynamically inside the ScoreboardModalContent for the floating animation.
    List<MatchPlayer> activePlayers = _players
        .where((p) => p.model.totalScore < widget.match.targetScore)
        .map((p) => p.model)
        .toList();

    showModalBottomSheet(
      context: context,
      backgroundColor: Colors.transparent,
      isScrollControlled: true,
      builder: (context) {
        return ShimmerBackground(
          child: Container(
            decoration: BoxDecoration(
              color: const Color(0xFF1E293B).withOpacity(0.85),
              borderRadius: const BorderRadius.vertical(
                top: Radius.circular(24),
              ),
            ),
            constraints: BoxConstraints(
              maxHeight: MediaQuery.of(context).size.height * 0.7,
            ),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                TweenAnimationBuilder<double>(
                  tween: Tween<double>(begin: 0.0, end: 1.0),
                  duration: const Duration(milliseconds: 800),
                  curve: Curves.easeInOutCubic,
                  builder: (context, value, child) {
                    return Stack(
                      children: [
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 24,
                            vertical: 20,
                          ),
                          decoration: const BoxDecoration(
                            color: Color(0xFF0F172A),
                            borderRadius: BorderRadius.only(
                              topLeft: Radius.circular(24),
                              topRight: Radius.circular(24),
                            ),
                          ),
                          child: Row(
                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                            children: [
                              const Row(
                                children: [
                                  Icon(
                                    Icons.leaderboard,
                                    color: Colors.white54,
                                    size: 22,
                                  ),
                                  SizedBox(width: 8),
                                  Text(
                                    "SCOREBOARD",
                                    style: TextStyle(
                                      fontSize: 18,
                                      fontWeight: FontWeight.w900,
                                      color: Colors.white54,
                                      letterSpacing: 2.0,
                                    ),
                                  ),
                                ],
                              ),
                              Row(
                                children: [
                                  GestureDetector(
                                    onTap: () => _readScoreboard(highestToLowest: false),
                                    child: Icon(
                                      Icons.arrow_upward,
                                      size: 24,
                                      color: Colors.white54,
                                    ),
                                  ),
                                  const SizedBox(width: 12),
                                  GestureDetector(
                                    onTap: () => _readScoreboard(highestToLowest: true),
                                    child: Icon(
                                      Icons.arrow_downward,
                                      size: 24,
                                      color: Colors.white54,
                                    ),
                                  ),
                                  const SizedBox(width: 12),
                                  GestureDetector(
                                    onTap: () => _readScoreboard(highestToLowest: false),
                                    child: Icon(
                                      _isSpeaking ? Icons.volume_off : _isSpeaking ? Icons.volume_off : Icons.volume_up,
                                      size: 24,
                                      color: Colors.white54,
                                    ),
                                  ),
                                  const SizedBox(width: 16),
                                  GestureDetector(
                                    onTap: () => Navigator.pop(context),
                                    child: Icon(
                                      Icons.close,
                                      size: 24,
                                      color: Colors.white54,
                                    ),
                                  ),
                                ],
                              ),
                            ],
                          ),
                        ),
                        ClipRect(
                          child: Align(
                            alignment: Alignment.centerLeft,
                            widthFactor: value,
                            child: Container(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 24,
                                vertical: 20,
                              ),
                              decoration: const BoxDecoration(
                                gradient: LinearGradient(
                                  begin: Alignment.centerLeft,
                                  end: Alignment.centerRight,
                                  colors: [
                                    Color(0xFF2563EB),
                                    Color(0xFF3B82F6),
                                  ],
                                ),
                                borderRadius: BorderRadius.only(
                                  topLeft: Radius.circular(24),
                                  topRight: Radius.circular(24),
                                ),
                              ),
                              child: Row(
                                mainAxisAlignment:
                                    MainAxisAlignment.spaceBetween,
                                children: [
                                  const Row(
                                    children: [
                                      Icon(
                                        Icons.leaderboard,
                                        color: Colors.white,
                                        size: 22,
                                      ),
                                      SizedBox(width: 8),
                                      Text(
                                        "SCOREBOARD",
                                        style: TextStyle(
                                          fontSize: 18,
                                          fontWeight: FontWeight.w900,
                                          color: Colors.white,
                                          letterSpacing: 2.0,
                                        ),
                                      ),
                                    ],
                                  ),
                                  Row(
                                    children: [
                                      GestureDetector(
                                        onTap: () => _readScoreboard(highestToLowest: false),
                                        child: Icon(
                                          Icons.arrow_upward,
                                          size: 24,
                                          color: Colors.white,
                                        ),
                                      ),
                                      const SizedBox(width: 12),
                                      GestureDetector(
                                        onTap: () => _readScoreboard(highestToLowest: true),
                                        child: Icon(
                                          Icons.arrow_downward,
                                          size: 24,
                                          color: Colors.white,
                                        ),
                                      ),
                                      const SizedBox(width: 12),
                                      GestureDetector(
                                        onTap: () => _readScoreboard(highestToLowest: false),
                                        child: Icon(
                                          _isSpeaking ? Icons.volume_off : Icons.volume_up,
                                          size: 24,
                                          color: Colors.white,
                                        ),
                                      ),
                                      const SizedBox(width: 16),
                                      GestureDetector(
                                        onTap: () => Navigator.pop(context),
                                        child: Icon(
                                          Icons.close,
                                          size: 24,
                                          color: Colors.white,
                                        ),
                                      ),
                                    ],
                                  ),
                                ],
                              ),
                            ),
                          ),
                        ),
                      ],
                    );
                  },
                ),
                Expanded(
                  child: Padding(
                    padding: const EdgeInsets.fromLTRB(16, 16, 16, 24),
                    child: SingleChildScrollView(
                      child: ScoreboardModalContent(players: activePlayers),
                    ),
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  void _showEditWrongShowPointsModal() {
    FocusManager.instance.primaryFocus?.unfocus();
    TextEditingController wsController = TextEditingController(
      text: _wrongShowPoints.toString(),
    );

    showDialog(
      context: context,
      builder: (context) {
        return Dialog(
          backgroundColor: Colors.transparent,
          child: Container(
            padding: const EdgeInsets.all(24),
            decoration: BoxDecoration(
              color: const Color(0xFF1E293B),
              borderRadius: BorderRadius.circular(24),
              border: Border.all(color: const Color(0xFFFFD700), width: 2),
            ),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                // Animated header icon
                TweenAnimationBuilder<double>(
                  tween: Tween(begin: 0.0, end: 1.0),
                  duration: const Duration(milliseconds: 600),
                  curve: Curves.elasticOut,
                  builder: (context, value, child) {
                    return Transform.scale(
                      scale: value,
                      child: Icon(
                        Icons.edit_document,
                        color: Color(0xFFFFD700),
                        size: 48,
                      ),
                    );
                  },
                ),
                const SizedBox(height: 16),
                const Text(
                  'EDIT WRONG SHOW POINT',
                  textAlign: TextAlign.center,
                  style: TextStyle(
                    color: Colors.white,
                    fontSize: 18,
                    fontWeight: FontWeight.bold,
                  ),
                ),
                const SizedBox(height: 16),
                TextField(
                  controller: wsController,
                  inputFormatters: [LengthLimitingTextInputFormatter(2)],
                  keyboardType: TextInputType.number,
                  style: const TextStyle(
                    color: Colors.white,
                    fontSize: 18,
                    fontWeight: FontWeight.bold,
                  ),
                  decoration: InputDecoration(
                    labelText: 'Points (e.g. 60)',
                    labelStyle: const TextStyle(color: Colors.white54),
                    filled: true,
                    fillColor: const Color(0xFF0F172A),
                    border: OutlineInputBorder(
                      borderRadius: BorderRadius.circular(12),
                      borderSide: BorderSide.none,
                    ),
                  ),
                ),
                const SizedBox(height: 24),
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                  children: [
                    TextButton(
                      onPressed: () => Navigator.pop(context),
                      child: const Text(
                        'NO',
                        style: TextStyle(
                          color: Colors.white54,
                          fontWeight: FontWeight.bold,
                        ),
                      ),
                    ),
                    ElevatedButton(
                      style: ElevatedButton.styleFrom(
                        backgroundColor: const Color(0xFFFFD700),
                        foregroundColor: const Color(0xFF0F172A),
                      ),
                      onPressed: () {
                        int? newPts = int.tryParse(wsController.text.trim());
                        if (newPts != null && newPts >= 0) {
                          setState(() {
                            _wrongShowPoints = newPts;
                            MatchPlayer.currentWrongShowPoints =
                                _wrongShowPoints;
                          });
                          _saveMatchData();
                          Navigator.pop(context);
                          ScaffoldMessenger.of(context).showSnackBar(
                            SnackBar(
                              content: Text(
                                'Wrong show point updated to $_wrongShowPoints!',
                                textAlign: TextAlign.center,
                                style: const TextStyle(
                                  fontWeight: FontWeight.bold,
                                  color: Color(0xFF0F172A),
                                ),
                              ),
                              backgroundColor: const Color(0xFFFFD700),
                              behavior: SnackBarBehavior.floating,
                              shape: RoundedRectangleBorder(
                                borderRadius: BorderRadius.circular(12),
                              ),
                            ),
                          );
                        }
                      },
                      child: const Text(
                        'YES',
                        style: TextStyle(fontWeight: FontWeight.bold),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  void _showAddPlayerModal() {
    final int availableSlots = widget.maxPlayers - _players.length;

    if (availableSlots <= 0) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text('Maximum ${widget.maxPlayers} players allowed.'),
          backgroundColor: Colors.redAccent,
        ),
      );
      return;
    }

    showDialog(
      context: context,
      builder: (context) {
        return AddPlayersModal(
          maxAllowed: availableSlots,
          onAdd: (List<String> newPlayers) {
            _addMultiplePlayers(newPlayers);
          },
        );
      },
    );
  }

  void _addMultiplePlayers(List<String> newNames) async {
    int currentRound = _getActiveEditableColumn();
    int totalActivePoints = 0;
    int activePlayersCount = 0;
    for (var p in _players) {
      if (p.model.totalScore < widget.match.targetScore) {
        totalActivePoints += p.model.totalScore;
        activePlayersCount++;
      }
    }
    int avgPoints = activePlayersCount > 0
        ? (totalActivePoints / activePlayersCount).round()
        : 0;

    setState(() {
      bool anyAdded = false;
      for (String name in newNames) {
        if (name.trim().isNotEmpty && _players.length < widget.maxPlayers) {
          int roundsToCreate = currentRound >= 5 ? currentRound + 1 : 5;
          var newModel = MatchPlayer(
            name: name.trim(),
            scores: List.generate(roundsToCreate, (_) => null, growable: true),
          );
          if (avgPoints > 0) {
            newModel.scores[currentRound] = avgPoints.toString();
          }
          _players.add(UIPlayer(newModel));
          anyAdded = true;
        }
      }

      if (anyAdded && avgPoints > 0) {
        OverlayEntry overlayEntry = OverlayEntry(
          builder: (context) => Positioned(
            top: MediaQuery.of(context).size.height / 2 - 30,
            width: MediaQuery.of(context).size.width,
            child: Material(
              color: Colors.transparent,
              child: Center(
                child: Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 24,
                    vertical: 12,
                  ),
                  decoration: BoxDecoration(
                    color: const Color(0xFF1E293B),
                    borderRadius: BorderRadius.circular(16),
                    border: Border.all(color: const Color(0xFFFFD700)),
                  ),
                  child: Text(
                    'Average points ($avgPoints) has been added for new player',
                    style: const TextStyle(
                      color: Color(0xFFFFD700),
                      fontWeight: FontWeight.bold,
                    ),
                  ),
                ),
              ),
            ),
          ),
        );
        Overlay.of(context).insert(overlayEntry);
        Future.delayed(const Duration(seconds: 2), () {
          if (mounted) {
            overlayEntry.remove();
          }
        });
      }
    });
    _saveMatchData();
  }

  void _removePlayer(int index) {
    showDialog(
      context: context,
      builder: (context) => Dialog(
        backgroundColor: Colors.transparent,
        child: Container(
          padding: const EdgeInsets.all(24),
          decoration: BoxDecoration(
            color: const Color(0xFF1E293B),
            borderRadius: BorderRadius.circular(24),
            border: Border.all(color: Colors.redAccent, width: 2),
          ),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(
                Icons.warning_amber_rounded,
                color: Colors.redAccent,
                size: 48,
              ),
              const SizedBox(height: 16),
              const Text(
                'Remove Player?',
                textAlign: TextAlign.center,
                style: TextStyle(
                  color: Colors.white,
                  fontSize: 18,
                  fontWeight: FontWeight.bold,
                ),
              ),
              const SizedBox(height: 12),
              const Text(
                'Are you sure you want to close this player?',
                textAlign: TextAlign.center,
                style: TextStyle(color: Colors.white70, fontSize: 14),
              ),
              const SizedBox(height: 24),
              Row(
                mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                children: [
                  TextButton(
                    onPressed: () => Navigator.pop(context),
                    child: const Text(
                      'Cancel',
                      style: TextStyle(color: Colors.white54),
                    ),
                  ),
                  ElevatedButton(
                    style: ElevatedButton.styleFrom(
                      backgroundColor: Colors.redAccent,
                      foregroundColor: Colors.white,
                    ),
                    onPressed: () {
                      Navigator.pop(context);
                      _executeRemovePlayer(index);
                    },
                    child: const Text(
                      'YES',
                      style: TextStyle(fontWeight: FontWeight.bold),
                    ),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }

  void _executeRemovePlayer(int index) {
    FocusManager.instance.primaryFocus?.unfocus();
    setState(() {
      _players.removeAt(index);
      _isRemoveMode = false; // Automatically turn off remove mode
    });
    _saveMatchData();
    _checkAndTriggerAutoFinish();

    if (_players.isEmpty) {
      Future.delayed(const Duration(milliseconds: 400), () {
        if (mounted && _players.isEmpty) {
          setState(() {});
        }
      });
    }
  }

  int _getNextEmptyColumn() {
    if (_players.isEmpty) return 0;

    int maxRounds = _players.first.controllers.length;
    int lastShowCol = -1;
    for (int i = maxRounds - 1; i >= 0; i--) {
      for (var p in _players) {
        if (i < p.controllers.length) {
          String text = p.controllers[i].text.trim().toUpperCase();
          if (text == 'S' || text == 'WS') {
            lastShowCol = i;
            break;
          }
        }
      }
      if (lastShowCol != -1) break;
    }

    int next = lastShowCol == -1 ? 0 : lastShowCol + 1;
    for (var p in _players) {
      p.ensureRoundExists(next);
    }
    return next;
  }

  int _getActiveEditableColumn() {
    if (_players.isEmpty) return 0;

    int maxRounds = _players.first.controllers.length;
    int lastShowCol = -1;
    for (int i = maxRounds - 1; i >= 0; i--) {
      for (var p in _players) {
        if (i < p.controllers.length) {
          String text = p.controllers[i].text.trim().toUpperCase();
          if (text == 'S' || text == 'WS') {
            lastShowCol = i;
            break;
          }
        }
      }
      if (lastShowCol != -1) break;
    }

    int active = lastShowCol == -1 ? 0 : lastShowCol;
    for (var p in _players) {
      p.ensureRoundExists(active);
    }
    return active;
  }

  bool _isRoundComplete(int roundIndex) {
    if (_players.isEmpty || roundIndex < 0) return false;
    for (var p in _players) {
      if (p.model.totalScore < widget.match.targetScore) {
        if (roundIndex >= p.controllers.length ||
            p.controllers[roundIndex].text.trim().isEmpty) {
          return false;
        }
      }
    }
    return true;
  }

  bool _isCurrentRoundUnlocked(int currentRound) {
    if (_players.isEmpty) return false;
    for (var p in _players) {
      if (currentRound < p.controllers.length) {
        String text = p.controllers[currentRound].text.trim().toUpperCase();
        if (text == 'S' || text == 'WS') {
          return true;
        }
      }
    }
    return false;
  }

  void _processShow(UIPlayer selectedPlayer) {
    int currentRound = _getNextEmptyColumn();
    selectedPlayer.controllers[currentRound].text = 'S';
    setState(() {});
    _saveMatchData();
  }

  void _processWrongShow(UIPlayer selectedPlayer) {
    int currentRound = _getNextEmptyColumn();
    selectedPlayer.controllers[currentRound].text = 'WS';
    for (var p in _players) {
      if (p != selectedPlayer &&
          p.model.totalScore < widget.match.targetScore) {
        p.controllers[currentRound].text = '0';
      }
    }
    setState(() {});
    _saveMatchData();
    if (selectedPlayer.model.totalScore >= widget.match.targetScore) {
      _checkPlayerOutThreshold(selectedPlayer, currentRound);
    } else {
      _checkAndTriggerAutoFinish();
    }
  }

  void _undoLastShow() {
    int lastShowCol = -1;
    // Find the latest column that contains 'S' or 'WS'
    int maxCols = _players.isNotEmpty ? _players[0].controllers.length : 0;
    for (int c = maxCols - 1; c >= 0; c--) {
      bool hasShow = false;
      for (var p in _players) {
        if (p.controllers[c].text == 'S' || p.controllers[c].text == 'WS') {
          hasShow = true;
          break;
        }
      }
      if (hasShow) {
        lastShowCol = c;
        break;
      }
    }

    if (lastShowCol != -1) {
      for (var p in _players) {
        p.controllers[lastShowCol].text = '';
      }
      
      if (_matchFinishedShown) {
         _matchFinishedShown = false;
      }
      
      setState(() {});
      _saveMatchData();
      
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('Undo successful! Round completely cleared.'),
          backgroundColor: Colors.green,
          duration: Duration(seconds: 2),
        ),
      );
    } else {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('No Show or Wrong Show to undo.'),
          backgroundColor: Colors.red,
          duration: Duration(seconds: 2),
        ),
      );
    }
  }

  Future<void> _readScoreboard({bool highestToLowest = false}) async {
    if (_isSpeaking) {
      await flutterTts.stop();
      return;
    }
    if (_players.isEmpty) return;
    
    // Note: For offline device TTS, we can only use available system voices. 
    // We request an Indian English male voice here as the closest standard alternative.
    await flutterTts.setLanguage("en-IN");
    await flutterTts.setPitch(1.0); // Normal pitch
    
    // flutter_tts uses 0.5 as normal speed (1.0x)
    await flutterTts.setSpeechRate(0.5);
    
    // Sort a copy of players by score
    final sortedPlayers = List<UIPlayer>.from(_players);
    if (highestToLowest) {
      sortedPlayers.sort((a, b) => b.model.totalScore.compareTo(a.model.totalScore));
    } else {
      sortedPlayers.sort((a, b) => a.model.totalScore.compareTo(b.model.totalScore));
    }
    
    String textToRead = "Current scoreboard. ";
    
    for (var p in sortedPlayers) {
      if (p.model.totalScore >= widget.match.targetScore) {
        textToRead += "${p.model.name} is out with ${p.model.totalScore} points. ";
      } else {
        textToRead += "${p.model.name} has ${p.model.totalScore} points. ";
      }
    }
    
    await flutterTts.speak(textToRead);
  }

  void _showPlayerSelectionModal(bool isWrongShow) {
    final activePlayers = _players
        .where((p) => p.model.totalScore < widget.match.targetScore)
        .toList();
    if (activePlayers.isEmpty) return;

    showDialog(
      context: context,
      builder: (context) {
        return Dialog(
          backgroundColor: Colors.transparent,
          insetPadding: const EdgeInsets.symmetric(
            horizontal: 24,
            vertical: 24,
          ),
          child: Container(
            decoration: BoxDecoration(
              color: const Color(0xFF1E293B),
              borderRadius: BorderRadius.circular(24),
              border: Border.all(
                color: isWrongShow ? Colors.redAccent : const Color(0xFF10B981),
                width: 1.5,
              ),
              boxShadow: const [
                BoxShadow(
                  color: Colors.black54,
                  blurRadius: 20,
                  offset: Offset(0, 5),
                ),
              ],
            ),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                // Animated Header
                TweenAnimationBuilder<double>(
                  tween: Tween<double>(begin: 0.0, end: 1.0),
                  duration: const Duration(milliseconds: 800),
                  curve: Curves.easeInOutCubic,
                  builder: (context, value, child) {
                    return Stack(
                      children: [
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 24,
                            vertical: 20,
                          ),
                          decoration: const BoxDecoration(
                            color: Color(0xFF0F172A),
                            borderRadius: BorderRadius.only(
                              topLeft: Radius.circular(24),
                              topRight: Radius.circular(24),
                            ),
                          ),
                          child: Row(
                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                            children: [
                              Row(
                                children: [
                                  Icon(
                                    isWrongShow
                                        ? Icons.cancel
                                        : Icons.check_circle,
                                    color: Colors.white54,
                                    size: 22,
                                  ),
                                  const SizedBox(width: 8),
                                  Text(
                                    isWrongShow
                                        ? "WRONG SHOW"
                                        : "SELECT WINNER",
                                    style: const TextStyle(
                                      fontSize: 16,
                                      fontWeight: FontWeight.w900,
                                      color: Colors.white54,
                                      letterSpacing: 1.5,
                                    ),
                                  ),
                                ],
                              ),
                              GestureDetector(
                                onTap: () => Navigator.pop(context),
                                child: Icon(
                                  Icons.close,
                                  size: 24,
                                  color: Colors.white54,
                                ),
                              ),
                            ],
                          ),
                        ),
                        ClipRect(
                          child: Align(
                            alignment: Alignment.centerLeft,
                            widthFactor: value,
                            child: Container(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 24,
                                vertical: 20,
                              ),
                              decoration: BoxDecoration(
                                gradient: LinearGradient(
                                  begin: Alignment.centerLeft,
                                  end: Alignment.centerRight,
                                  colors: isWrongShow
                                      ? [Colors.redAccent, Colors.red]
                                      : [
                                          const Color(0xFF10B981),
                                          Colors.greenAccent,
                                        ],
                                ),
                                borderRadius: const BorderRadius.only(
                                  topLeft: Radius.circular(24),
                                  topRight: Radius.circular(24),
                                ),
                              ),
                              child: Row(
                                mainAxisAlignment:
                                    MainAxisAlignment.spaceBetween,
                                children: [
                                  Row(
                                    children: [
                                      Icon(
                                        isWrongShow
                                            ? Icons.cancel
                                            : Icons.check_circle,
                                        color: Colors.white,
                                        size: 22,
                                      ),
                                      const SizedBox(width: 8),
                                      Text(
                                        isWrongShow
                                            ? "WRONG SHOW"
                                            : "SELECT WINNER",
                                        style: const TextStyle(
                                          fontSize: 16,
                                          fontWeight: FontWeight.w900,
                                          color: Colors.white,
                                          letterSpacing: 1.5,
                                        ),
                                      ),
                                    ],
                                  ),
                                  GestureDetector(
                                    onTap: () => Navigator.pop(context),
                                    child: Icon(
                                      Icons.close,
                                      size: 24,
                                      color: Colors.white,
                                    ),
                                  ),
                                ],
                              ),
                            ),
                          ),
                        ),
                      ],
                    );
                  },
                ),
                Padding(
                  padding: const EdgeInsets.all(24.0),
                  child: Column(
                    children: [
                      Text(
                        isWrongShow
                            ? 'Who made the wrong show?'
                            : 'Who made the show?',
                        style: const TextStyle(
                          color: Colors.white70,
                          fontSize: 16,
                        ),
                      ),
                      const SizedBox(height: 16),
                      Column(
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: activePlayers
                            .map(
                              (p) => Padding(
                                padding: const EdgeInsets.only(bottom: 12.0),
                                child: ElevatedButton(
                                  style: ElevatedButton.styleFrom(
                                    backgroundColor: const Color(0xFF0F172A),
                                    foregroundColor: Colors.white,
                                    padding: const EdgeInsets.symmetric(
                                      vertical: 16,
                                      horizontal: 20,
                                    ),
                                    shape: RoundedRectangleBorder(
                                      borderRadius: BorderRadius.circular(12),
                                      side: const BorderSide(
                                        color: Colors.white12,
                                      ),
                                    ),
                                  ),
                                  onPressed: () {
                                    if (isWrongShow) {
                                      Navigator.pop(context); // close selection
                                      _confirmWrongShow(p);
                                    } else {
                                      Navigator.pop(context);
                                      _processShow(p);
                                    }
                                  },
                                  child: Text(
                                    p.model.name,
                                    style: const TextStyle(
                                      fontWeight: FontWeight.bold,
                                      fontSize: 16,
                                    ),
                                  ),
                                ),
                              ),
                            )
                            .toList(),
                      ),
                      const SizedBox(height: 4),
                    ],
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  void _confirmWrongShow(UIPlayer selectedPlayer) {
    showDialog(
      context: context,
      builder: (context) => Dialog(
        backgroundColor: Colors.transparent,
        child: Container(
          padding: const EdgeInsets.all(24),
          decoration: BoxDecoration(
            color: const Color(0xFF1E293B),
            borderRadius: BorderRadius.circular(24),
            border: Border.all(color: Colors.redAccent, width: 2),
          ),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(
                Icons.warning_amber_rounded,
                color: Colors.redAccent,
                size: 48,
              ),
              const SizedBox(height: 16),
              Text(
                'Confirm Wrong Show for ${selectedPlayer.model.name}?',
                textAlign: TextAlign.center,
                style: const TextStyle(
                  color: Colors.white,
                  fontSize: 18,
                  fontWeight: FontWeight.bold,
                ),
              ),
              const SizedBox(height: 12),
              Text(
                'This will give them $_wrongShowPoints points and everyone else 0 points.',
                textAlign: TextAlign.center,
                style: const TextStyle(color: Colors.white70, fontSize: 14),
              ),
              const SizedBox(height: 24),
              Row(
                mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                children: [
                  TextButton(
                    onPressed: () => Navigator.pop(context),
                    child: const Text(
                      'Cancel',
                      style: TextStyle(color: Colors.white54),
                    ),
                  ),
                  ElevatedButton(
                    style: ElevatedButton.styleFrom(
                      backgroundColor: Colors.redAccent,
                      foregroundColor: Colors.white,
                    ),
                    onPressed: () {
                      Navigator.pop(context);
                      _processWrongShow(selectedPlayer);
                    },
                    child: const Text(
                      'YES',
                      style: TextStyle(fontWeight: FontWeight.bold),
                    ),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }

  void _checkPlayerOutThreshold(UIPlayer player, int roundIndex) {
    if (player.model.totalScore >= widget.match.targetScore) {
      String key = "${player.model.name}_$roundIndex";
      if (!_warnedOutKeys.contains(key)) {
        _warnedOutKeys.add(key);
        _showOutConfirmationModal(player, roundIndex);
      }
    } else {
      String key = "${player.model.name}_$roundIndex";
      _warnedOutKeys.remove(key);
    }
  }

  void _showOutConfirmationModal(UIPlayer player, int roundIndex) {
    showDialog(
      context: context,
      barrierDismissible: false,
      builder: (context) {
        return Dialog(
          backgroundColor: Colors.transparent,
          insetPadding: const EdgeInsets.symmetric(
            horizontal: 24,
            vertical: 24,
          ),
          child: Container(
            decoration: BoxDecoration(
              color: const Color(0xFF1E293B),
              borderRadius: BorderRadius.circular(24),
              border: Border.all(color: Colors.redAccent, width: 2.0),
              boxShadow: const [
                BoxShadow(
                  color: Colors.black54,
                  blurRadius: 20,
                  offset: Offset(0, 5),
                ),
              ],
            ),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                // Header
                Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 24,
                    vertical: 20,
                  ),
                  decoration: const BoxDecoration(
                    color: Color(0xFF3B1E22),
                    borderRadius: BorderRadius.only(
                      topLeft: Radius.circular(22),
                      topRight: Radius.circular(22),
                    ),
                  ),
                  child: Row(
                    children: [
                      const Icon(
                        Icons.warning_amber_rounded,
                        color: Colors.redAccent,
                        size: 28,
                      ),
                      const SizedBox(width: 12),
                      const Expanded(
                        child: Text(
                          'PLAYER OUT WARNING!',
                          style: TextStyle(
                            color: Colors.white,
                            fontSize: 18,
                            fontWeight: FontWeight.bold,
                            letterSpacing: 1.0,
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
                // Content
                Padding(
                  padding: const EdgeInsets.all(24.0),
                  child: Column(
                    children: [
                      Text(
                        '${player.model.name} reached ${player.model.totalScore} points (Limit: ${widget.match.targetScore}).',
                        textAlign: TextAlign.center,
                        style: const TextStyle(
                          color: Colors.white,
                          fontSize: 16,
                          fontWeight: FontWeight.w600,
                        ),
                      ),
                      const SizedBox(height: 12),
                      const Text(
                        'This score will eliminate them from the match! Do you confirm this elimination?',
                        textAlign: TextAlign.center,
                        style: TextStyle(color: Colors.white70, fontSize: 14),
                      ),
                      const SizedBox(height: 24),
                      Row(
                        children: [
                          Expanded(
                            child: ElevatedButton(
                              style: ElevatedButton.styleFrom(
                                backgroundColor: const Color(0xFF0F172A),
                                padding: const EdgeInsets.symmetric(
                                  vertical: 14,
                                ),
                                shape: RoundedRectangleBorder(
                                  borderRadius: BorderRadius.circular(12),
                                  side: const BorderSide(
                                    color: Colors.blueAccent,
                                  ),
                                ),
                              ),
                              onPressed: () {
                                Navigator.pop(context);
                                setState(() {
                                  _warnedOutKeys.remove(
                                    "${player.model.name}_$roundIndex",
                                  );
                                  player.controllers[roundIndex].text = '';
                                  player.updateModelFromControllers();
                                  _saveMatchData();
                                });
                              },
                              child: const Text(
                                'No (Re-enter)',
                                style: TextStyle(
                                  color: Colors.white,
                                  fontWeight: FontWeight.bold,
                                  fontSize: 15,
                                ),
                              ),
                            ),
                          ),
                          const SizedBox(width: 12),
                          Expanded(
                            child: ElevatedButton(
                              style: ElevatedButton.styleFrom(
                                backgroundColor: Colors.redAccent,
                                padding: const EdgeInsets.symmetric(
                                  vertical: 14,
                                ),
                                shape: RoundedRectangleBorder(
                                  borderRadius: BorderRadius.circular(12),
                                ),
                              ),
                              onPressed: () {
                                Navigator.pop(context);
                                _checkAndTriggerAutoFinish();
                              },
                              child: const Text(
                                'Yes (Out)',
                                style: TextStyle(
                                  color: Colors.white,
                                  fontWeight: FontWeight.bold,
                                  fontSize: 15,
                                ),
                              ),
                            ),
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    UIPlayer? maxP;
    UIPlayer? minP;
    if (_players.isNotEmpty) {
      maxP = _players.reduce(
        (a, b) => a.model.totalScore > b.model.totalScore ? a : b,
      );
      minP = _players.reduce(
        (a, b) => a.model.totalScore < b.model.totalScore ? a : b,
      );
    }

    return Scaffold(
      backgroundColor: const Color(0xFF0B1319),
      appBar: AppBar(
        automaticallyImplyLeading: false,
        backgroundColor: const Color(0xFF0F172A),
        elevation: 10,
        shadowColor: Colors.black54,
        title: _players.isEmpty
            ? Text(
                '${widget.match.gameName} SCORES',
                style: const TextStyle(
                  fontWeight: FontWeight.w900,
                  letterSpacing: 1.0,
                  fontSize: 16,
                  color: Colors.white,
                ),
              )
            : Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  Expanded(
                    child: Text(
                      'MAX: ${maxP!.model.name}',
                      style: const TextStyle(
                        color: Colors.redAccent,
                        fontSize: 13,
                        fontWeight: FontWeight.bold,
                      ),
                      overflow: TextOverflow.ellipsis,
                    ),
                  ),
                  Text(
                    'TARGET: ${widget.match.targetScore}',
                    style: const TextStyle(
                      color: Color(0xFFFFD700),
                      fontSize: 13,
                      fontWeight: FontWeight.w900,
                    ),
                  ),
                  Expanded(
                    child: Text(
                      'MIN: ${minP!.model.name}',
                      style: const TextStyle(
                        color: Colors.greenAccent,
                        fontSize: 13,
                        fontWeight: FontWeight.bold,
                      ),
                      textAlign: TextAlign.right,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ),
                ],
              ),
        iconTheme: const IconThemeData(color: Color(0xFFFFD700)),
        actions: [],
      ),
      body: Stack(
        children: [
          _players.isEmpty
              ? Center(
                  child: Column(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      Icon(
                        Icons.group_add,
                        size: 80,
                        color: Colors.white.withOpacity(0.1),
                      ),
                      const SizedBox(height: 16),
                      const Text(
                        'No players yet.',
                        style: TextStyle(color: Colors.white54, fontSize: 18),
                      ),
                      const SizedBox(height: 8),
                      const Text(
                        'Tap the + button to add players.',
                        style: TextStyle(color: Colors.white38, fontSize: 14),
                      ),
                    ],
                  ),
                )
              : Column(
                  children: [
                    Padding(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 16.0,
                        vertical: 12.0,
                      ),
                      child: Row(
                        children: [
                          Expanded(
                            child: ElevatedButton.icon(
                              style: ElevatedButton.styleFrom(
                                backgroundColor: const Color(0xFF10B981),
                                foregroundColor: Colors.white,
                                padding: const EdgeInsets.symmetric(
                                  vertical: 12,
                                ),
                                shape: RoundedRectangleBorder(
                                  borderRadius: BorderRadius.circular(12),
                                ),
                                elevation: 5,
                              ),
                              icon: const Icon(Icons.check_circle, size: 20),
                              label: const Text(
                                'SHOW',
                                style: TextStyle(
                                  fontWeight: FontWeight.w900,
                                  letterSpacing: 1.5,
                                ),
                              ),
                              onPressed: () => _showPlayerSelectionModal(false),
                            ),
                          ),
                          const SizedBox(width: 12),
                          Expanded(
                            child: ElevatedButton.icon(
                              style: ElevatedButton.styleFrom(
                                backgroundColor: Colors.redAccent,
                                foregroundColor: Colors.white,
                                padding: const EdgeInsets.symmetric(
                                  vertical: 12,
                                ),
                                shape: RoundedRectangleBorder(
                                  borderRadius: BorderRadius.circular(12),
                                ),
                                elevation: 5,
                              ),
                              icon: const Icon(Icons.cancel, size: 20),
                              label: const Text(
                                'WRONG SHOW',
                                style: TextStyle(
                                  fontWeight: FontWeight.w900,
                                  letterSpacing: 1.0,
                                  fontSize: 13,
                                ),
                              ),
                              onPressed: () => _showPlayerSelectionModal(true),
                            ),
                          ),
                        ],
                      ),
                    ),
                    Expanded(
                      child: Padding(
                        padding: const EdgeInsets.only(bottom: 80.0),
                        child: ListView.builder(
                          itemCount: _players.length,
                          itemBuilder: (context, index) {
                            int currentRound = _getActiveEditableColumn();
                            bool isUnlocked = _isCurrentRoundUnlocked(
                              currentRound,
                            );
                            return PlayerItemWidget(
                              player: _players[index],
                              index: index,
                              isRemoving: false,
                              isRemoveMode: _isRemoveMode,
                              targetScore: widget.match.targetScore,
                              currentRound: currentRound,
                              isCurrentRoundUnlocked: isUnlocked,
                              onRemove: () => _removePlayer(index),
                              onScoreChanged: (int roundIndex) {
                                _players[index].updateModelFromControllers();
                                _saveMatchData();
                                setState(() {});
                                _checkPlayerOutThreshold(
                                  _players[index],
                                  roundIndex,
                                );
                              },
                            );
                          },
                        ),
                      ),
                    ),
                  ],
                ),
        ],
      ),
      floatingActionButton: _players.isEmpty
          ? FloatingActionButton.extended(
              heroTag: 'add_btn',
              onPressed: _showAddPlayerModal,
              backgroundColor: const Color(0xFFFFD700),
              foregroundColor: const Color(0xFF0F172A),
              elevation: 8,
              icon: const Icon(Icons.add),
              label: const Text(
                'ADD PLAYER',
                style: TextStyle(fontWeight: FontWeight.bold),
              ),
            )
          : Row(
              mainAxisAlignment: MainAxisAlignment.end,
              children: [
                FloatingActionButton(
                  heroTag: 'read_score_btn',
                  onPressed: _readScoreboard,
                  backgroundColor: const Color(0xFF1E293B),
                  foregroundColor: Colors.blueAccent,
                  elevation: 8,
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(16),
                    side: const BorderSide(color: Colors.blueAccent, width: 1),
                  ),
                  child: Icon(_isSpeaking ? Icons.volume_off : Icons.volume_up),
                ),
                const SizedBox(width: 12),
                FloatingActionButton.extended(
                  heroTag: 'score_board_btn',
                  onPressed: _showLeaderboardModal,
                  backgroundColor: const Color(0xFF1E293B),
                  foregroundColor: const Color(0xFFFFD700),
                  elevation: 8,
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(16),
                    side: const BorderSide(color: Color(0xFFFFD700), width: 1),
                  ),
                  icon: const Icon(Icons.leaderboard),
                  label: const Text(
                    'SCORE',
                    style: TextStyle(fontWeight: FontWeight.bold),
                  ),
                ),
                const SizedBox(width: 12),
                PopupMenuButton<String>(
                  onSelected: (value) {
                    if (value == 'add') {
                      _showAddPlayerModal();
                    } else if (value == 'remove') {
                      setState(() {
                        _isRemoveMode = !_isRemoveMode;
                      });
                    } else if (value == 'edit_ws') {
                      _showEditWrongShowPointsModal();
                    } else if (value == 'finish') {
                      _finishMatch();
                    } else if (value == 'undo') {
                      _undoLastShow();
                    }
                  },
                  offset: const Offset(0, -120),
                  color: const Color(0xFF1E293B),
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(16),
                    side: const BorderSide(color: Color(0xFFFFD700), width: 1),
                  ),
                  child: Container(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 16,
                      vertical: 16,
                    ),
                    decoration: BoxDecoration(
                      color: const Color(0xFFFFD700),
                      borderRadius: BorderRadius.circular(16),
                      boxShadow: const [
                        BoxShadow(color: Colors.black45, blurRadius: 8),
                      ],
                    ),
                    child: Icon(
                      Icons.more_vert,
                      color: Color(0xFF0F172A),
                      size: 28,
                    ),
                  ),
                  itemBuilder: (context) => [
                    const PopupMenuItem(
                      value: 'add',
                      child: Row(
                        children: [
                          Icon(Icons.person_add, color: Color(0xFFFFD700)),
                          SizedBox(width: 12),
                          Text(
                            'Add Player',
                            style: TextStyle(
                              color: Colors.white,
                              fontWeight: FontWeight.bold,
                            ),
                          ),
                        ],
                      ),
                    ),
                    PopupMenuItem(
                      value: 'remove',
                      child: Row(
                        children: [
                          Icon(Icons.person_remove, color: Colors.redAccent),
                          const SizedBox(width: 12),
                          Text(
                            'Remove Player',
                            style: TextStyle(
                              color: Colors.white,
                              fontWeight: FontWeight.bold,
                            ),
                          ),
                        ],
                      ),
                    ),
                    const PopupMenuItem(
                      value: 'edit_ws',
                      child: Row(
                        children: [
                          Icon(Icons.edit_document, color: Colors.orangeAccent),
                          SizedBox(width: 12),
                          Text(
                            'Edit Wrong Show Point',
                            style: TextStyle(
                              color: Colors.white,
                              fontWeight: FontWeight.bold,
                            ),
                          ),
                        ],
                      ),
                    ),
                    const PopupMenuItem(
                      value: 'undo',
                      child: Row(
                        children: [
                          Icon(Icons.undo, color: Colors.blueAccent),
                          SizedBox(width: 12),
                          Text(
                            'Undo Last Show',
                            style: TextStyle(
                              color: Colors.white,
                              fontWeight: FontWeight.bold,
                            ),
                          ),
                        ],
                      ),
                    ),
                    const PopupMenuItem(
                      value: 'finish',
                      child: Row(
                        children: [
                          Icon(Icons.sports_score, color: Colors.greenAccent),
                          SizedBox(width: 12),
                          Text(
                            'Finish Match',
                            style: TextStyle(
                              color: Colors.white,
                              fontWeight: FontWeight.bold,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ],
            ),
    );
  }
}

class PlayerItemWidget extends StatefulWidget {
  final UIPlayer player;
  final int index;
  final bool isRemoving;
  final VoidCallback onRemove;
  final int targetScore;
  final int currentRound;
  final bool isCurrentRoundUnlocked;
  final bool isRemoveMode;
  final Function(int) onScoreChanged;

  const PlayerItemWidget({
    super.key,
    required this.player,
    required this.index,
    required this.isRemoving,
    required this.onRemove,
    required this.targetScore,
    required this.currentRound,
    required this.isCurrentRoundUnlocked,
    required this.isRemoveMode,
    required this.onScoreChanged,
  });

  @override
  State<PlayerItemWidget> createState() => _PlayerItemWidgetState();
}

class _PlayerItemWidgetState extends State<PlayerItemWidget> {
  void _onFieldChanged(int roundIndex, String? val) {
    if (mounted) {
      setState(() {});
      widget.onScoreChanged(roundIndex);
    }
  }

  Widget _buildScoreTextField(int index, bool isOut) {
    String textVal = widget.player.controllers[index].text.trim().toUpperCase();
    bool isShow = textVal == 'S';
    bool isWrongShow = textVal == 'WS';
    bool isLocked = isShow || isWrongShow;

    // Only the current round's box is enabled
    bool isEnabledBox = (index == widget.currentRound);
    bool isEnabled = !isOut && isEnabledBox && widget.isCurrentRoundUnlocked;

    Color textColor = Colors.white;
    if (isShow) {
      textColor = Colors.greenAccent;
    } else if (isWrongShow)
      textColor = Colors.redAccent;
    else if (!isEnabled)
      textColor = Colors.white24;

    return TextField(
      controller: widget.player.controllers[index],
      onChanged: (val) => _onFieldChanged(index, val),
      enabled:
          isEnabled ||
          isLocked ||
          textVal
              .isNotEmpty, // Keep it enabled if it has text so color shows properly, but make it readOnly
      readOnly: isLocked || !isEnabled,
      inputFormatters: [
        LengthLimitingTextInputFormatter(2),
        MaxScoreInputFormatter(50),
      ],
      keyboardType: isLocked
          ? TextInputType.text
          : const TextInputType.numberWithOptions(signed: true),
      textAlign: TextAlign.center,
      style: TextStyle(
        color: textColor,
        fontWeight: FontWeight.bold,
        fontSize: isLocked ? 16 : 13,
      ),
      decoration: InputDecoration(
        contentPadding: EdgeInsets.zero,
        filled: true,
        fillColor: (isEnabled || isLocked)
            ? const Color(0xFF0F172A)
            : const Color(0xFF0F172A).withOpacity(isOut ? 0.2 : 0.5),
        border: isEnabledBox
            ? OutlineInputBorder(
                borderRadius: BorderRadius.circular(6),
                borderSide: const BorderSide(
                  color: Colors.blueAccent,
                  width: 1.5,
                ),
              )
            : OutlineInputBorder(
                borderRadius: BorderRadius.circular(6),
                borderSide: BorderSide.none,
              ),
        enabledBorder: isEnabledBox
            ? OutlineInputBorder(
                borderRadius: BorderRadius.circular(6),
                borderSide: const BorderSide(
                  color: Colors.blueAccent,
                  width: 1.5,
                ),
              )
            : OutlineInputBorder(
                borderRadius: BorderRadius.circular(6),
                borderSide: BorderSide.none,
              ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(6),
          borderSide: BorderSide(
            color: isWrongShow ? Colors.redAccent : Colors.yellow,
            width: 2.0,
          ),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    widget.player.updateModelFromControllers();
    final int currentTotal = widget.player.model.totalScore;
    final bool isOut = currentTotal >= widget.targetScore;

    return Container(
      margin: const EdgeInsets.symmetric(horizontal: 4, vertical: 6),
      padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 8),
      decoration: BoxDecoration(
        color: isOut ? const Color(0xFF3B1E22) : const Color(0xFF1E293B),
        borderRadius: BorderRadius.circular(12),
        border: Border.all(
          color: isOut ? Colors.red.withOpacity(0.5) : Colors.white10,
        ),
        boxShadow: [
          BoxShadow(
            color: Colors.black.withOpacity(0.2),
            blurRadius: 5,
            offset: const Offset(0, 2),
          ),
        ],
      ),
      child: Column(
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.center,
            children: [
              // Badge
              Container(
                width: 22,
                height: 22,
                decoration: BoxDecoration(
                  color: isOut ? Colors.red[900] : const Color(0xFF0F172A),
                  shape: BoxShape.circle,
                  border: Border.all(
                    color: isOut ? Colors.redAccent : const Color(0xFFFFD700),
                    width: 1.0,
                  ),
                ),
                child: Center(
                  child: Text(
                    '${widget.index + 1}',
                    style: TextStyle(
                      color: isOut ? Colors.white : const Color(0xFFFFD700),
                      fontWeight: FontWeight.bold,
                      fontSize: 10,
                    ),
                  ),
                ),
              ),
              const SizedBox(width: 6),

              // Name (Left Side)
              Container(
                width: 55,
                alignment: Alignment.centerLeft,
                child: Text(
                  widget.player.model.name,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    color: isOut ? Colors.red[200] : Colors.white,
                    fontSize: 13,
                    fontWeight: FontWeight.bold,
                    decoration: isOut ? TextDecoration.lineThrough : null,
                  ),
                ),
              ),
              const SizedBox(width: 4),

              // Square Input Boxes dynamically wrapping per 5 rounds
              Expanded(
                child: Column(
                  children: List.generate(
                    (widget.player.controllers.length / 5).ceil(),
                    (rowIndex) {
                      return Padding(
                        padding: EdgeInsets.only(
                          bottom:
                              rowIndex <
                                  (widget.player.controllers.length / 5)
                                          .ceil() -
                                      1
                              ? 4.0
                              : 0.0,
                        ),
                        child: Row(
                          mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                          children: List.generate(5, (colIndex) {
                            int absIndex = rowIndex * 5 + colIndex;
                            if (absIndex >= widget.player.controllers.length) {
                              return const Expanded(child: SizedBox());
                            }
                            return Expanded(
                              child: Container(
                                margin: const EdgeInsets.symmetric(
                                  horizontal: 1.5,
                                ),
                                height: 36,
                                child: _buildScoreTextField(absIndex, isOut),
                              ),
                            );
                          }),
                        ),
                      );
                    },
                  ),
                ),
              ),

              const SizedBox(width: 4),

              // Remove button
              if (widget.isRemoveMode && !widget.isRemoving)
                GestureDetector(
                  onTap: widget.onRemove,
                  child: Padding(
                    padding: const EdgeInsets.only(left: 2.0),
                    child: Icon(
                      Icons.cancel,
                      color: Colors.redAccent.withOpacity(0.8),
                      size: 18,
                    ),
                  ),
                ),
            ],
          ),

          // Total Score at the Bottom Right Corner of the Box
          Padding(
            padding: const EdgeInsets.only(top: 4.0, bottom: 4.0, right: 12.0),
            child: Align(
              alignment: Alignment.centerRight,
              child: isOut
                  ? Text(
                      'OUT ($currentTotal)',
                      style: const TextStyle(
                        fontSize: 14,
                        fontWeight: FontWeight.w900,
                        letterSpacing: 1.0,
                        color: Colors.redAccent,
                      ),
                    )
                  : Shimmer.fromColors(
                      baseColor: const Color(0xFFFFD700), // Start with gold
                      highlightColor:
                          Colors.white, // Shimmer sliding with white
                      period: const Duration(milliseconds: 2000),
                      child: Text(
                        'TOTAL: $currentTotal',
                        style: const TextStyle(
                          fontSize: 14,
                          fontWeight: FontWeight.w900,
                          letterSpacing: 1.0,
                          color: Color(0xFFFFD700),
                        ),
                      ),
                    ),
            ),
          ),
        ],
      ),
    );
  }
}

class AddPlayersModal extends StatefulWidget {
  final int maxAllowed;
  final Function(List<String>) onAdd;

  const AddPlayersModal({
    super.key,
    required this.maxAllowed,
    required this.onAdd,
  });

  @override
  State<AddPlayersModal> createState() => _AddPlayersModalState();
}

class _AddPlayersModalState extends State<AddPlayersModal> {
  int? _selectedCount;
  final List<TextEditingController> _controllers = [];

  void _selectCount(int count) {
    setState(() {
      _selectedCount = count;
      _controllers.clear();
      for (int i = 0; i < count; i++) {
        _controllers.add(TextEditingController());
      }
    });
  }

  @override
  void dispose() {
    for (var controller in _controllers) {
      controller.dispose();
    }
    super.dispose();
  }

  void _submit() {
    List<String> names = _controllers.map((c) => c.text.trim()).toList();
    if (names.any((name) => name.isEmpty)) {
      showDialog(
        context: context,
        builder: (ctx) => Dialog(
          backgroundColor: Colors.transparent,
          child: Container(
            padding: const EdgeInsets.all(24),
            decoration: BoxDecoration(
              color: const Color(0xFF1E293B),
              borderRadius: BorderRadius.circular(24),
              border: Border.all(color: Colors.redAccent, width: 2),
              boxShadow: const [
                BoxShadow(
                  color: Colors.black54,
                  blurRadius: 20,
                  offset: Offset(0, 5),
                ),
              ],
            ),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                const Icon(
                  Icons.warning_amber_rounded,
                  color: Colors.redAccent,
                  size: 48,
                ),
                const SizedBox(height: 16),
                const Text(
                  'Missing Player Names',
                  style: TextStyle(
                    color: Colors.white,
                    fontSize: 18,
                    fontWeight: FontWeight.bold,
                  ),
                ),
                const SizedBox(height: 12),
                Text(
                  'You selected $_selectedCount players. Please enter names for all $_selectedCount players before adding!',
                  textAlign: TextAlign.center,
                  style: const TextStyle(color: Colors.white70, fontSize: 14),
                ),
                const SizedBox(height: 24),
                ElevatedButton(
                  style: ElevatedButton.styleFrom(
                    backgroundColor: Colors.redAccent,
                    foregroundColor: Colors.white,
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(12),
                    ),
                    padding: const EdgeInsets.symmetric(
                      horizontal: 32,
                      vertical: 12,
                    ),
                  ),
                  onPressed: () => Navigator.pop(ctx),
                  child: const Text(
                    'OK',
                    style: TextStyle(fontWeight: FontWeight.bold, fontSize: 15),
                  ),
                ),
              ],
            ),
          ),
        ),
      );
      return;
    }
    widget.onAdd(names);
    Navigator.pop(context);
  }

  @override
  Widget build(BuildContext context) {
    return Dialog(
      backgroundColor: Colors.transparent,
      insetPadding: const EdgeInsets.symmetric(horizontal: 24, vertical: 24),
      child: Container(
        decoration: BoxDecoration(
          color: const Color(0xFF1E293B),
          borderRadius: BorderRadius.circular(24),
          border: Border.all(color: const Color(0xFFFFD700), width: 1.5),
          boxShadow: const [
            BoxShadow(
              color: Colors.black54,
              blurRadius: 20,
              offset: Offset(0, 5),
            ),
          ],
        ),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            // Animated Header
            TweenAnimationBuilder<double>(
              tween: Tween<double>(begin: 0.0, end: 1.0),
              duration: const Duration(milliseconds: 800),
              curve: Curves.easeInOutCubic,
              builder: (context, value, child) {
                return Stack(
                  children: [
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 24,
                        vertical: 20,
                      ),
                      decoration: const BoxDecoration(
                        color: Color(0xFF0F172A),
                        borderRadius: BorderRadius.only(
                          topLeft: Radius.circular(24),
                          topRight: Radius.circular(24),
                        ),
                      ),
                      child: Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Row(
                            children: [
                              const Icon(
                                Icons.group_add,
                                color: Colors.white54,
                                size: 22,
                              ),
                              const SizedBox(width: 8),
                              Text(
                                _selectedCount == null
                                    ? "ADD PLAYERS"
                                    : "ENTER NAMES",
                                style: const TextStyle(
                                  fontSize: 16,
                                  fontWeight: FontWeight.w900,
                                  color: Colors.white54,
                                  letterSpacing: 1.5,
                                ),
                              ),
                            ],
                          ),
                          GestureDetector(
                            onTap: () => Navigator.pop(context),
                            child: Icon(
                              Icons.close,
                              size: 24,
                              color: Colors.white54,
                            ),
                          ),
                        ],
                      ),
                    ),
                    ClipRect(
                      child: Align(
                        alignment: Alignment.centerLeft,
                        widthFactor: value,
                        child: Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 24,
                            vertical: 20,
                          ),
                          decoration: const BoxDecoration(
                            gradient: LinearGradient(
                              begin: Alignment.centerLeft,
                              end: Alignment.centerRight,
                              colors: [Color(0xFFD4AF37), Color(0xFFFFD700)],
                            ),
                            borderRadius: BorderRadius.only(
                              topLeft: Radius.circular(24),
                              topRight: Radius.circular(24),
                            ),
                          ),
                          child: Row(
                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                            children: [
                              Row(
                                children: [
                                  if (_selectedCount != null)
                                    GestureDetector(
                                      onTap: () => setState(() {
                                        _selectedCount = null;
                                        _controllers.clear();
                                      }),
                                      child: const Padding(
                                        padding: EdgeInsets.only(right: 8),
                                        child: Icon(
                                          Icons.arrow_back,
                                          color: Color(0xFF0F172A),
                                          size: 22,
                                        ),
                                      ),
                                    )
                                  else
                                    const Icon(
                                      Icons.group_add,
                                      color: Color(0xFF0F172A),
                                      size: 22,
                                    ),
                                  const SizedBox(width: 8),
                                  Text(
                                    _selectedCount == null
                                        ? "ADD PLAYERS"
                                        : "ENTER NAMES",
                                    style: const TextStyle(
                                      fontSize: 16,
                                      fontWeight: FontWeight.w900,
                                      color: Color(0xFF0F172A),
                                      letterSpacing: 1.5,
                                    ),
                                  ),
                                ],
                              ),
                              Row(
                                mainAxisSize: MainAxisSize.min,
                                children: [
                                  if (_selectedCount != null) ...[
                                    GestureDetector(
                                      onTap: _submit,
                                      child: Container(
                                        padding: const EdgeInsets.symmetric(
                                          horizontal: 14,
                                          vertical: 6,
                                        ),
                                        decoration: BoxDecoration(
                                          color: const Color(0xFF0F172A),
                                          borderRadius: BorderRadius.circular(
                                            16,
                                          ),
                                          boxShadow: const [
                                            BoxShadow(
                                              color: Colors.black26,
                                              blurRadius: 4,
                                              offset: Offset(0, 2),
                                            ),
                                          ],
                                        ),
                                        child: const Text(
                                          'ADD',
                                          style: TextStyle(
                                            color: Color(0xFFFFD700),
                                            fontWeight: FontWeight.w900,
                                            fontSize: 13,
                                            letterSpacing: 1.0,
                                          ),
                                        ),
                                      ),
                                    ),
                                    const SizedBox(width: 12),
                                  ],
                                  GestureDetector(
                                    onTap: () => Navigator.pop(context),
                                    child: Icon(
                                      Icons.close,
                                      size: 24,
                                      color: Color(0xFF0F172A),
                                    ),
                                  ),
                                ],
                              ),
                            ],
                          ),
                        ),
                      ),
                    ),
                  ],
                );
              },
            ),
            const SizedBox(height: 16),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 8),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  if (_selectedCount == null)
                    Flexible(
                      child: SingleChildScrollView(
                        child: Wrap(
                          spacing: 12,
                          runSpacing: 12,
                          alignment: WrapAlignment.center,
                          children: List.generate(widget.maxAllowed, (index) {
                            final int count = index + 1;
                            return InkWell(
                              onTap: () => _selectCount(count),
                              borderRadius: BorderRadius.circular(12),
                              child: Container(
                                width: 60,
                                height: 60,
                                decoration: BoxDecoration(
                                  color: const Color(0xFF0F172A),
                                  borderRadius: BorderRadius.circular(12),
                                  border: Border.all(
                                    color: const Color(0xFFFFD700),
                                    width: 1,
                                  ),
                                ),
                                child: Center(
                                  child: Text(
                                    '$count',
                                    style: const TextStyle(
                                      color: Color(0xFFFFD700),
                                      fontSize: 24,
                                      fontWeight: FontWeight.bold,
                                    ),
                                  ),
                                ),
                              ),
                            );
                          }),
                        ),
                      ),
                    )
                  else
                    Flexible(
                      child: ListView.separated(
                        shrinkWrap: true,
                        itemCount: _selectedCount!,
                        separatorBuilder: (context, index) =>
                            const SizedBox(height: 16),
                        itemBuilder: (context, index) {
                          return TextField(
                            controller: _controllers[index],
                            autofocus: index == 0,
                            style: const TextStyle(
                              color: Colors.white,
                              fontSize: 16,
                            ),
                            textInputAction: index == _selectedCount! - 1
                                ? TextInputAction.done
                                : TextInputAction.next,
                            onSubmitted: (_) {
                              if (index == _selectedCount! - 1) {
                                _submit();
                              }
                            },
                            decoration: InputDecoration(
                              hintText: 'Player ${index + 1} Name',
                              hintStyle: const TextStyle(color: Colors.white38),
                              filled: true,
                              fillColor: const Color(0xFF0F172A),
                              border: OutlineInputBorder(
                                borderRadius: BorderRadius.circular(12),
                                borderSide: BorderSide.none,
                              ),
                              focusedBorder: OutlineInputBorder(
                                borderRadius: BorderRadius.circular(12),
                                borderSide: const BorderSide(
                                  color: Color(0xFFFFD700),
                                  width: 1.5,
                                ),
                              ),
                            ),
                          );
                        },
                      ),
                    ),
                  const SizedBox(height: 10),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class MaxScoreInputFormatter extends TextInputFormatter {
  final int maxScore;
  MaxScoreInputFormatter(this.maxScore);

  @override
  TextEditingValue formatEditUpdate(
    TextEditingValue oldValue,
    TextEditingValue newValue,
  ) {
    if (newValue.text.isEmpty) return newValue;
    String text = newValue.text.trim().toUpperCase();
    if (text == 'S' || text == 'WS' || text == '-') {
      return newValue;
    }
    int? val = int.tryParse(text);
    if (val != null) {
      if (val > maxScore) {
        return const TextEditingValue(
          text: '50',
          selection: TextSelection.collapsed(offset: 2),
        );
      }
      return newValue;
    }
    return oldValue;
  }
}
