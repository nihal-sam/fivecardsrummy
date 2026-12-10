import 'package:flutter/material.dart';
import '../widgets/shimmer_background.dart';
import '../widgets/animated_card_hand.dart';
import '../widgets/setup_match_modal.dart';
import '../models/match_model.dart';
import '../utils/storage_helper.dart';
import 'game_score_page.dart';
import 'package:intl/intl.dart';
import '../main.dart';

class FiveCardsPage extends StatefulWidget {
  const FiveCardsPage({super.key});

  @override
  State<FiveCardsPage> createState() => _FiveCardsPageState();
}

class _FiveCardsPageState extends State<FiveCardsPage> {
  List<GameMatch> _matches = [];
  bool _showFinished = false;

  @override
  void initState() {
    super.initState();
    _loadMatches();
  }

  Future<void> _loadMatches() async {
    final matches = await StorageHelper.getMatches('5 CARDS');
    // Sort so newest are first
    matches.sort((a, b) => b.date.compareTo(a.date));
    if (mounted) {
      setState(() {
        _matches = matches;
      });
    }
  }

  void _resumeMatch(GameMatch match) {
    AudioManager.introPlayer.stop();
    Navigator.push(
      context,
      MaterialPageRoute(
        builder: (context) => GameScorePage(
          match: match,
          maxPlayers: 10,
        ),
      ),
    ).then((_) => _loadMatches());
  }

  void _deleteMatch(String id) async {
    await StorageHelper.deleteMatch(id);
    _loadMatches();
  }

  @override
  Widget build(BuildContext context) {
    return ShimmerBackground(
      child: SingleChildScrollView(
        child: Column(
          children: [
          const SizedBox(height: 20),
          const AnimatedCardHand(cardCount: 5),
          const SizedBox(height: 20),
          const Text(
            '5 CARDS ROOM',
            style: TextStyle(
              color: Colors.white,
              fontSize: 28,
              fontWeight: FontWeight.w900,
              letterSpacing: 4.0,
            ),
          ),
          const SizedBox(height: 16),
          ElevatedButton(
            onPressed: () async {
              AudioManager.introPlayer.stop();
              final newMatch = await SetupMatchModal.show(context, '5 CARDS', 10);
              if (newMatch != null && mounted) {
                await Navigator.push(
                  context,
                  MaterialPageRoute(
                    builder: (context) => GameScorePage(
                      match: newMatch,
                      maxPlayers: 10,
                    ),
                  ),
                );
                // Reload matches after returning from score page
                _loadMatches();
              }
            },
            style: ElevatedButton.styleFrom(
              backgroundColor: const Color(0xFFFFD700),
              foregroundColor: const Color(0xFF0F172A),
              padding: const EdgeInsets.symmetric(horizontal: 40, vertical: 15),
              shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(30),
              ),
              elevation: 10,
              shadowColor: const Color(0xFFFFD700).withOpacity(0.5),
            ),
            child: const Text(
              'NEW GAME',
              style: TextStyle(
                fontSize: 18,
                fontWeight: FontWeight.bold,
                letterSpacing: 1.5,
              ),
            ),
          ),
          const SizedBox(height: 16),
          
          // Toggle Buttons
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16.0),
            child: Container(
              decoration: BoxDecoration(
                color: const Color(0xFF0B1319),
                borderRadius: BorderRadius.circular(12),
                border: Border.all(color: Colors.white10),
              ),
              child: Row(
                children: [
                  Expanded(
                    child: GestureDetector(
                      onTap: () => setState(() => _showFinished = false),
                      child: Container(
                        padding: const EdgeInsets.symmetric(vertical: 12),
                        decoration: BoxDecoration(
                          color: !_showFinished ? const Color(0xFF1E293B) : Colors.transparent,
                          borderRadius: BorderRadius.circular(12),
                          border: !_showFinished ? Border.all(color: const Color(0xFFFFD700), width: 1.5) : null,
                        ),
                        child: Center(
                          child: Text(
                            'IN PROGRESS',
                            style: TextStyle(
                              color: !_showFinished ? const Color(0xFFFFD700) : Colors.white54,
                              fontWeight: FontWeight.bold,
                              fontSize: 14,
                            ),
                          ),
                        ),
                      ),
                    ),
                  ),
                  Expanded(
                    child: GestureDetector(
                      onTap: () => setState(() => _showFinished = true),
                      child: Container(
                        padding: const EdgeInsets.symmetric(vertical: 12),
                        decoration: BoxDecoration(
                          color: _showFinished ? const Color(0xFF1E293B) : Colors.transparent,
                          borderRadius: BorderRadius.circular(12),
                          border: _showFinished ? Border.all(color: const Color(0xFFFFD700), width: 1.5) : null,
                        ),
                        child: Center(
                          child: Text(
                            'FINISHED',
                            style: TextStyle(
                              color: _showFinished ? const Color(0xFFFFD700) : Colors.white54,
                              fontWeight: FontWeight.bold,
                              fontSize: 14,
                            ),
                          ),
                        ),
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 16),
          
          // Match History Section
          Builder(
            builder: (context) {
              final filteredMatches = _matches.where((m) => m.isFinished == _showFinished).toList();
              
              if (filteredMatches.isEmpty) {
                return Padding(
                  padding: const EdgeInsets.only(top: 40.0),
                  child: Center(
                    child: Text(
                      _showFinished ? 'No finished matches.' : 'No matches in progress.',
                      style: const TextStyle(color: Colors.white54)
                    ),
                  ),
                );
              }
              
              return ListView.builder(
                shrinkWrap: true,
                physics: const NeverScrollableScrollPhysics(),
                padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
                itemCount: filteredMatches.length,
                itemBuilder: (context, index) {
                  final match = filteredMatches[index];
                  return _buildMatchCard(match);
                },
              );
            }
          ),
        ],
      ),
      ),
    );
  }

  Widget _buildMatchCard(GameMatch match) {
    final String dateStr = DateFormat('MMM dd, yyyy - hh:mm a').format(match.date);
    
    return Container(
      margin: const EdgeInsets.only(bottom: 12),
      decoration: BoxDecoration(
        color: const Color(0xFF0B1319),
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: match.isFinished ? const Color(0xFFFFD700).withOpacity(0.5) : Colors.white10, width: 1.5),
        boxShadow: [
          BoxShadow(
            color: Colors.black.withOpacity(0.4),
            blurRadius: 10,
            offset: const Offset(0, 4),
          )
        ],
      ),
      child: Padding(
        padding: const EdgeInsets.all(16.0),
        child: Row(
          children: [
            // Left side info
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Icon(match.isFinished ? Icons.emoji_events : Icons.play_circle_fill, 
                           color: match.isFinished ? const Color(0xFFFFD700) : Colors.blueAccent, size: 20),
                      const SizedBox(width: 8),
                      Text(
                        match.isFinished ? 'FINISHED' : 'IN PROGRESS',
                        style: TextStyle(
                          color: match.isFinished ? const Color(0xFFFFD700) : Colors.blueAccent,
                          fontWeight: FontWeight.bold,
                          fontSize: 12,
                          letterSpacing: 1.0,
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 8),
                  Text(
                    dateStr,
                    style: const TextStyle(color: Colors.white70, fontSize: 14),
                  ),
                  const SizedBox(height: 4),
                  Text(
                    'Target Score: ${match.targetScore} • Players: ${match.players.length}',
                    style: const TextStyle(color: Colors.white54, fontSize: 12),
                  ),
                  if (match.isFinished && match.winnerName != null) ...[
                    const SizedBox(height: 8),
                    Row(
                      children: [
                        const Icon(Icons.star, color: Color(0xFFFFD700), size: 16),
                        const SizedBox(width: 4),
                        Text(
                          'Winner: ${match.winnerName}',
                          style: const TextStyle(color: Colors.white, fontWeight: FontWeight.bold),
                        ),
                      ],
                    ),
                  ],
                ],
              ),
            ),
            
            // Actions
            Column(
              children: [
                if (!match.isFinished)
                  ElevatedButton(
                    onPressed: () => _resumeMatch(match),
                    style: ElevatedButton.styleFrom(
                      backgroundColor: const Color(0xFF1E293B),
                      foregroundColor: Colors.white,
                      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
                    ),
                    child: const Text('RESUME'),
                  )
                else
                  ElevatedButton(
                    onPressed: () => _resumeMatch(match),
                    style: ElevatedButton.styleFrom(
                      backgroundColor: const Color(0xFF1E293B),
                      foregroundColor: Colors.white54,
                      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
                    ),
                    child: const Text('VIEW'),
                  ),
                const SizedBox(height: 8),
                GestureDetector(
                  onTap: () => _deleteMatch(match.id),
                  child: const Text('DELETE', style: TextStyle(color: Colors.redAccent, fontSize: 10, fontWeight: FontWeight.bold)),
                ),
              ],
            )
          ],
        ),
      ),
    );
  }
}
