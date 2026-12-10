import 'package:flutter/material.dart';
import '../models/match_model.dart';


class SetupMatchModal extends StatefulWidget {
  final String gameName;
  final int maxPlayers;

  const SetupMatchModal({
    super.key,
    required this.gameName,
    required this.maxPlayers,
  });

  static Future<GameMatch?> show(BuildContext context, String gameName, int maxPlayers) async {
    return await showModalBottomSheet<GameMatch?>(
      context: context,
      isScrollControlled: true,
      backgroundColor: Colors.transparent,
      builder: (context) => SetupMatchModal(gameName: gameName, maxPlayers: maxPlayers),
    );
  }

  @override
  State<SetupMatchModal> createState() => _SetupMatchModalState();
}

class _SetupMatchModalState extends State<SetupMatchModal> {
  final TextEditingController _targetScoreController = TextEditingController();

  void _startGame() {
    final int? target = int.tryParse(_targetScoreController.text);
    if (target == null || target <= 0) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Please enter a valid target score (e.g. 100, 201)')),
      );
      return;
    }

    final newMatch = GameMatch(
      id: DateTime.now().millisecondsSinceEpoch.toString(), // Simple unique ID
      gameName: widget.gameName,
      targetScore: target,
      date: DateTime.now(),
      players: [],
    );

    Navigator.pop(context, newMatch); // Close modal and return the match
  }

  @override
  void dispose() {
    _targetScoreController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: EdgeInsets.only(bottom: MediaQuery.of(context).viewInsets.bottom),
      child: Container(
        decoration: const BoxDecoration(
          color: Color(0xFF1E293B),
          borderRadius: BorderRadius.only(
            topLeft: Radius.circular(24),
            topRight: Radius.circular(24),
          ),
          boxShadow: [
            BoxShadow(color: Colors.black54, blurRadius: 20, offset: Offset(0, -5))
          ],
        ),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            // Animated Header Replacement
            TweenAnimationBuilder<double>(
              tween: Tween<double>(begin: 0.0, end: 1.0),
              duration: const Duration(milliseconds: 800),
              curve: Curves.easeInOutCubic,
              builder: (context, value, child) {
                return Stack(
                  children: [
                    // Base Header (Dark)
                    Container(
                      padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 20),
                      decoration: const BoxDecoration(
                        color: Color(0xFF0F172A),
                        borderRadius: BorderRadius.only(topLeft: Radius.circular(24), topRight: Radius.circular(24)),
                      ),
                      child: Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          const Row(
                            children: [
                              Icon(Icons.settings, color: Colors.white54, size: 22),
                              SizedBox(width: 8),
                              Text("MATCH SETUP", style: TextStyle(fontSize: 18, fontWeight: FontWeight.w900, color: Colors.white54, letterSpacing: 2.0)),
                            ],
                          ),
                          GestureDetector(
                            onTap: () => Navigator.pop(context), 
                            child: const Icon(Icons.close, size: 24, color: Colors.white54)
                          ),
                        ],
                      ),
                    ),
                    // Revealing Header (Gold)
                    ClipRect(
                      child: Align(
                        alignment: Alignment.centerLeft,
                        widthFactor: value,
                        child: Container(
                          padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 20),
                          decoration: const BoxDecoration(
                            gradient: LinearGradient(
                              begin: Alignment.centerLeft, 
                              end: Alignment.centerRight, 
                              colors: [Color(0xFFFFC107), Color(0xFFFFD700)]
                            ),
                            borderRadius: BorderRadius.only(topLeft: Radius.circular(24), topRight: Radius.circular(24)),
                          ),
                          child: Row(
                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                            children: [
                              const Row(
                                children: [
                                  Icon(Icons.settings, color: Color(0xFF0F172A), size: 22),
                                  SizedBox(width: 8),
                                  Text("MATCH SETUP", style: TextStyle(fontSize: 18, fontWeight: FontWeight.w900, color: Color(0xFF0F172A), letterSpacing: 2.0)),
                                ],
                              ),
                              GestureDetector(
                                onTap: () => Navigator.pop(context), 
                                child: const Icon(Icons.close, size: 24, color: Color(0xFF0F172A))
                              ),
                            ],
                          ),
                        ),
                      ),
                    ),
                  ],
                );
              }
            ),
            Padding(
              padding: const EdgeInsets.all(24.0),
              child: Column(
                children: [
                  const Text(
              'What is the Target/Elimination Score?',
              style: TextStyle(color: Colors.white70, fontSize: 16),
            ),
            const SizedBox(height: 16),
            TextField(
              controller: _targetScoreController,
              autofocus: true,
              keyboardType: TextInputType.number,
              style: const TextStyle(color: Colors.white, fontSize: 24, fontWeight: FontWeight.bold),
              textAlign: TextAlign.center,
              decoration: InputDecoration(
                hintText: 'e.g. 100',
                hintStyle: const TextStyle(color: Colors.white24),
                filled: true,
                fillColor: const Color(0xFF0F172A),
                border: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(12),
                  borderSide: BorderSide.none,
                ),
                focusedBorder: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(12),
                  borderSide: const BorderSide(color: Color(0xFFFFD700), width: 1.5),
                ),
              ),
              onSubmitted: (_) => _startGame(),
            ),
            const SizedBox(height: 24),
            SizedBox(
              width: double.infinity,
              height: 50,
              child: ElevatedButton(
                style: ElevatedButton.styleFrom(
                  backgroundColor: const Color(0xFFFFD700),
                  foregroundColor: const Color(0xFF0F172A),
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(12),
                  ),
                  elevation: 5,
                ),
                onPressed: _startGame,
                child: const Text(
                  'CREATE MATCH',
                  style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold, letterSpacing: 1.5),
                ),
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
