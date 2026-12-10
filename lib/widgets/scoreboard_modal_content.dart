import 'package:flutter/material.dart';
import '../models/match_model.dart';

class ScoreboardModalContent extends StatefulWidget {
  final List<MatchPlayer> players;

  const ScoreboardModalContent({super.key, required this.players});

  @override
  State<ScoreboardModalContent> createState() => _ScoreboardModalContentState();
}

class _ScoreboardModalContentState extends State<ScoreboardModalContent> {
  late List<MatchPlayer> _originalPlayers;
  late List<MatchPlayer> _sortedPlayers;
  bool _isSorted = false;
  bool _startCounting = false;

  @override
  void initState() {
    super.initState();
    _originalPlayers = List.from(widget.players);
    _sortedPlayers = List.from(widget.players);
    _sortedPlayers.sort((a, b) => b.totalScore.compareTo(a.totalScore));
    
    // Start number counting immediately after modal slides up
    Future.delayed(const Duration(milliseconds: 300), () {
      if (mounted) {
        setState(() {
          _startCounting = true;
        });
      }
    });

    // Start physical floating reorder slightly after numbers start counting
    Future.delayed(const Duration(milliseconds: 800), () {
      if (mounted) {
        setState(() {
          _isSorted = true;
        });
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    // 64 container height + 12 margin = 76 total row space
    const double rowHeight = 76.0;
    final double totalHeight = widget.players.length * rowHeight;
    
    final List<Color> rankColors = const [
      Color(0xFFFFD700), // 1. Gold
      Color(0xFF38BDF8), // 2. Sky Blue
      Color(0xFF4ADE80), // 3. Green
      Color(0xFFA78BFA), // 4. Purple
      Color(0xFFF472B6), // 5. Pink
      Color(0xFFFBBF24), // 6. Amber
      Color(0xFF34D399), // 7. Emerald
      Color(0xFFFB923C), // 8. Orange
      Color(0xFF60A5FA), // 9. Blue
      Color(0xFFF87171), // 10. Red
    ];

    return SizedBox(
      height: totalHeight,
      child: Stack(
        children: List.generate(_originalPlayers.length, (i) {
          final p = _originalPlayers[i];
          final targetIndex = _isSorted ? _sortedPlayers.indexOf(p) : i;
          final topPosition = targetIndex * rowHeight;

          return AnimatedPositioned(
            key: ValueKey(p.name),
            duration: const Duration(milliseconds: 1200),
            curve: Curves.easeInOutCubic,
            top: topPosition,
            left: 0,
            right: 0,
            height: 64, // Explicit container height
            child: Container(
              padding: const EdgeInsets.symmetric(horizontal: 16),
              decoration: BoxDecoration(
                color: const Color(0xFF0F172A),
                borderRadius: BorderRadius.circular(12),
                border: Border.all(color: Colors.white10),
              ),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  Row(
                    children: [
                      SizedBox(
                        width: 30,
                        child: Text(
                          '${targetIndex + 1}.',
                          style: const TextStyle(
                            color: Colors.white54,
                            fontSize: 16,
                            fontWeight: FontWeight.bold,
                          ),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Text(
                        p.name,
                        style: const TextStyle(
                          color: Colors.white,
                          fontSize: 18,
                          fontWeight: FontWeight.bold,
                        ),
                      ),
                    ],
                  ),
                  TweenAnimationBuilder<int>(
                    tween: IntTween(begin: 0, end: _startCounting ? p.totalScore : 0),
                    duration: const Duration(milliseconds: 2000),
                    curve: Curves.easeOutExpo,
                    builder: (context, value, child) {
                      Color numColor = rankColors[targetIndex % rankColors.length];
                      return Text(
                        '$value',
                        style: TextStyle(
                          color: numColor,
                          fontSize: 20,
                          fontWeight: FontWeight.w900,
                        ),
                      );
                    },
                  ),
                ],
              ),
            ),
          );
        }),
      ),
    );
  }
}
