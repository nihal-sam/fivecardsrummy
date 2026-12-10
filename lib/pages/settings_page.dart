import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:audioplayers/audioplayers.dart';
import '../models/match_model.dart';
import '../utils/storage_helper.dart';
import 'dart:convert';

class SettingsPage extends StatelessWidget {
  const SettingsPage({super.key});

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFF0F172A),
      appBar: AppBar(
        title: const Text('Settings', style: TextStyle(color: Colors.white, fontWeight: FontWeight.bold)),
        backgroundColor: const Color(0xFF1E293B),
        iconTheme: const IconThemeData(color: Colors.white),
      ),
      body: ListView(
        padding: const EdgeInsets.all(16.0),
        children: [
          _buildMenuCard(
            context,
            title: 'Winner Audio',
            icon: Icons.music_note,
            color: Colors.blueAccent,
            onTap: () {
              Navigator.push(context, MaterialPageRoute(builder: (_) => const WinnerAudioPage()));
            },
          ),
          const SizedBox(height: 12),
          _buildMenuCard(
            context,
            title: 'Most Wins List',
            icon: Icons.emoji_events,
            color: const Color(0xFFFFD700),
            onTap: () {
              Navigator.push(context, MaterialPageRoute(builder: (_) => const LeaderboardPage()));
            },
          ),
        ],
      ),
    );
  }

  Widget _buildMenuCard(BuildContext context, {required String title, required IconData icon, required Color color, required VoidCallback onTap}) {
    return Card(
      color: const Color(0xFF1E293B),
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
      elevation: 4,
      child: ListTile(
        contentPadding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
        leading: Icon(icon, color: color, size: 32),
        title: Text(
          title,
          style: const TextStyle(
            color: Colors.white,
            fontSize: 18,
            fontWeight: FontWeight.bold,
          ),
        ),
        trailing: const Icon(Icons.arrow_forward_ios, color: Colors.white54, size: 20),
        onTap: onTap,
      ),
    );
  }
}

class WinnerAudioPage extends StatefulWidget {
  const WinnerAudioPage({super.key});

  @override
  State<WinnerAudioPage> createState() => _WinnerAudioPageState();
}

class _WinnerAudioPageState extends State<WinnerAudioPage> {
  int _selectedSongIndex = 0;
  final AudioPlayer _audioPlayer = AudioPlayer();
  int _playingIndex = -1;

  final List<Map<String, dynamic>> _songs = [
    {
      'title': 'Victory Song 1',
      'file': 'victory_song.mp3',
      'startSec': 26,
      'durationSec': 20,
    },
    {
      'title': 'Victory Song 2',
      'file': 'victory_song.mp3',
      'startSec': 99,
      'durationSec': 16,
    },
    {
      'title': 'Intro Theme',
      'file': 'intro_audio.mp4',
      'startSec': 0,
      'durationSec': 15,
    },
  ];

  @override
  void initState() {
    super.initState();
    _loadSettings();
  }

  Future<void> _loadSettings() async {
    final prefs = await SharedPreferences.getInstance();
    setState(() {
      _selectedSongIndex = prefs.getInt('selected_victory_song') ?? 0;
    });
  }

  Future<void> _saveSettings(int index) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setInt('selected_victory_song', index);
    setState(() {
      _selectedSongIndex = index;
    });
  }

  Future<void> _togglePlay(int index) async {
    if (_playingIndex == index) {
      await _audioPlayer.stop();
      setState(() {
        _playingIndex = -1;
      });
    } else {
      await _audioPlayer.stop();
      final song = _songs[index];
      await _audioPlayer.play(
        AssetSource(song['file']),
        position: Duration(seconds: song['startSec']),
      );
      setState(() {
        _playingIndex = index;
      });
      
      Future.delayed(Duration(seconds: song['durationSec']), () {
        if (mounted && _playingIndex == index) {
          _audioPlayer.stop();
          setState(() {
            _playingIndex = -1;
          });
        }
      });
    }
  }

  @override
  void dispose() {
    _audioPlayer.stop();
    _audioPlayer.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFF0F172A),
      appBar: AppBar(
        title: const Text('Winner Audio', style: TextStyle(color: Colors.white, fontWeight: FontWeight.bold)),
        backgroundColor: const Color(0xFF1E293B),
        iconTheme: const IconThemeData(color: Colors.white),
      ),
      body: Padding(
        padding: const EdgeInsets.all(16.0),
        child: ListView.builder(
          itemCount: _songs.length,
          itemBuilder: (context, index) {
            final song = _songs[index];
            final isSelected = _selectedSongIndex == index;
            final isPlaying = _playingIndex == index;

            return Card(
              color: const Color(0xFF1E293B),
              shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(12),
                side: BorderSide(
                  color: isSelected ? const Color(0xFFFFD700) : Colors.transparent,
                  width: 2,
                ),
              ),
              margin: const EdgeInsets.only(bottom: 12),
              child: ListTile(
                title: Text(
                  song['title'],
                  style: const TextStyle(
                    color: Colors.white,
                    fontWeight: FontWeight.bold,
                  ),
                ),
                leading: Icon(
                  isSelected ? Icons.radio_button_checked : Icons.radio_button_unchecked,
                  color: isSelected ? const Color(0xFFFFD700) : Colors.white54,
                ),
                trailing: IconButton(
                  icon: Icon(
                    isPlaying ? Icons.stop_circle : Icons.play_circle_fill,
                    color: isPlaying ? Colors.redAccent : Colors.blueAccent,
                    size: 32,
                  ),
                  onPressed: () => _togglePlay(index),
                ),
                onTap: () {
                  _saveSettings(index);
                },
              ),
            );
          },
        ),
      ),
    );
  }
}

class LeaderboardPage extends StatefulWidget {
  const LeaderboardPage({super.key});

  @override
  State<LeaderboardPage> createState() => _LeaderboardPageState();
}

class _LeaderboardPageState extends State<LeaderboardPage> {
  List<MapEntry<String, int>> rummySorted = [];
  List<MapEntry<String, int>> fiveCardsSorted = [];
  bool isLoading = true;

  @override
  void initState() {
    super.initState();
    _loadLeaderboard();
  }

  Future<void> _loadLeaderboard() async {
    final prefs = await SharedPreferences.getInstance();
    List<String> savedList = prefs.getStringList(StorageHelper.matchesKey) ?? [];
    
    Map<String, int> rummyWins = {};
    Map<String, int> fiveCardsWins = {};

    for (String jsonStr in savedList) {
      final map = jsonDecode(jsonStr);
      final match = GameMatch.fromJson(map);
      if (match.isFinished && match.winnerName != null && match.winnerName!.trim().isNotEmpty) {
        String winner = match.winnerName!.trim();
        if (match.gameName.toUpperCase() == 'RUMMY') {
          rummyWins[winner] = (rummyWins[winner] ?? 0) + 1;
        } else if (match.gameName.toUpperCase() == '5 CARDS' || match.gameName.toUpperCase() == 'FIVE CARDS') {
          fiveCardsWins[winner] = (fiveCardsWins[winner] ?? 0) + 1;
        }
      }
    }

    var rSorted = rummyWins.entries.toList()..sort((a, b) => b.value.compareTo(a.value));
    var fSorted = fiveCardsWins.entries.toList()..sort((a, b) => b.value.compareTo(a.value));

    if (mounted) {
      setState(() {
        // take up to top 5
        rummySorted = rSorted.take(5).toList();
        fiveCardsSorted = fSorted.take(5).toList();
        isLoading = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFF0F172A),
      appBar: AppBar(
        title: const Text('Most Wins List', style: TextStyle(color: Colors.white, fontWeight: FontWeight.bold)),
        backgroundColor: const Color(0xFF1E293B),
        iconTheme: const IconThemeData(color: Colors.white),
      ),
      body: isLoading 
        ? const Center(child: CircularProgressIndicator(color: Color(0xFFFFD700)))
        : Padding(
            padding: const EdgeInsets.all(16.0),
            child: SingleChildScrollView(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  _buildSectionHeader('Top 5 Rummy Wins', Icons.emoji_events, Colors.blueAccent),
                  const SizedBox(height: 12),
                  if (rummySorted.isEmpty)
                    _buildEmptyState()
                  else
                    ...rummySorted.map((e) => _buildPlayerTile(e, Colors.blueAccent)),
                  
                  const SizedBox(height: 32),
                  
                  _buildSectionHeader('Top 5 Five Cards Wins', Icons.emoji_events, Colors.greenAccent),
                  const SizedBox(height: 12),
                  if (fiveCardsSorted.isEmpty)
                    _buildEmptyState()
                  else
                    ...fiveCardsSorted.map((e) => _buildPlayerTile(e, Colors.greenAccent)),
                ],
              ),
            ),
          ),
    );
  }

  Widget _buildSectionHeader(String title, IconData icon, Color iconColor) {
    return Row(
      children: [
        Icon(icon, color: iconColor, size: 28),
        const SizedBox(width: 12),
        Text(
          title,
          style: const TextStyle(
            color: Colors.white,
            fontSize: 20,
            fontWeight: FontWeight.bold,
          ),
        ),
      ],
    );
  }

  Widget _buildEmptyState() {
    return const Padding(
      padding: EdgeInsets.symmetric(vertical: 16),
      child: Text(
        'No wins recorded yet.',
        style: TextStyle(color: Colors.white54, fontSize: 16),
      ),
    );
  }

  Widget _buildPlayerTile(MapEntry<String, int> entry, Color iconColor) {
    return Card(
      color: const Color(0xFF1E293B),
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
      margin: const EdgeInsets.only(bottom: 8),
      child: ListTile(
        leading: CircleAvatar(
          backgroundColor: iconColor.withValues(alpha: 0.2),
          child: Icon(Icons.person, color: iconColor),
        ),
        title: Text(
          entry.key,
          style: const TextStyle(
            color: Colors.white,
            fontWeight: FontWeight.bold,
            fontSize: 16,
          ),
        ),
        trailing: Container(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
          decoration: BoxDecoration(
            color: const Color(0xFFFFD700).withValues(alpha: 0.1),
            borderRadius: BorderRadius.circular(20),
            border: Border.all(color: const Color(0xFFFFD700), width: 1),
          ),
          child: Text(
            "${entry.value} Wins",
            style: const TextStyle(
              color: Color(0xFFFFD700),
              fontWeight: FontWeight.bold,
              fontSize: 14,
            ),
          ),
        ),
      ),
    );
  }
}
