import 'package:flutter/material.dart';
import 'package:shimmer/shimmer.dart';
import 'package:audioplayers/audioplayers.dart';
import 'pages/five_cards_page.dart';
import 'pages/rummy_page.dart';
import 'pages/settings_page.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> with SingleTickerProviderStateMixin {
  late TabController _tabController;

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 2, vsync: this);
  }

  @override
  void dispose() {
    _tabController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: const Color(0xFF0F172A), // Dark slate background
      appBar: AppBar(
        backgroundColor: const Color(0xFF0B1319), // Darker header
        elevation: 10,
        shadowColor: Colors.black.withOpacity(0.5),
        title: Row(
          children: [
            ClipRRect(
              borderRadius: BorderRadius.circular(6),
              child: Image.asset(
                'assets/joker_logo.jpg',
                width: 44,
                height: 44,
                fit: BoxFit.contain,
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Hero(
                tag: 'app_title',
                child: Material(
                  type: MaterialType.transparency,
                  child: FittedBox(
                    fit: BoxFit.scaleDown,
                    alignment: Alignment.centerLeft,
                    child: Shimmer.fromColors(
                      baseColor: const Color(0xFFFFD700),
                      highlightColor: Colors.white,
                      child: const Text(
                        'FIVE CARD RUMMY',
                        style: TextStyle(
                          fontWeight: FontWeight.w900,
                          letterSpacing: 2.0,
                          fontSize: 18,
                        ),
                      ),
                    ),
                  ),
                ),
              ),
            ),
          ],
        ),
        actions: [
          IconButton(
            icon: const Icon(Icons.settings, color: Colors.white),
            onPressed: () {
              Navigator.push(
                context,
                MaterialPageRoute(builder: (context) => const SettingsPage()),
              );
            },
          ),
        ],
        bottom: TabBar(
          controller: _tabController,
          indicatorColor: const Color(0xFFFFD700),
          indicatorWeight: 4,
          indicatorSize: TabBarIndicatorSize.tab,
          labelColor: const Color(0xFFFFD700), // Gold for selected
          unselectedLabelColor: Colors.white54,
          labelStyle: const TextStyle(
            fontWeight: FontWeight.bold, 
            fontSize: 16, 
            letterSpacing: 2.0,
          ),
          unselectedLabelStyle: const TextStyle(
            fontWeight: FontWeight.w600, 
            fontSize: 16, 
            letterSpacing: 1.0,
          ),
          tabs: const [
            Tab(text: '5 CARDS'),
            Tab(text: 'RUMMY'),
          ],
        ),
      ),
      body: TabBarView(
        controller: _tabController,
        children: const [
          FiveCardsPage(),
          RummyPage(),
        ],
      ),
    );
  }
}
