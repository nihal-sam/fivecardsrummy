import 'package:flutter/material.dart';
import 'package:audioplayers/audioplayers.dart';
import 'splash_screen.dart';

class AudioManager {
  static final AudioPlayer introPlayer = AudioPlayer();
  
  static void playIntro() {
    introPlayer.play(AssetSource('intro_audio.mp4'));
    Future.delayed(const Duration(seconds: 15), () {
      introPlayer.stop();
    });
  }
}

void main() {
  runApp(const MyApp());
}

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Five Cards Rummy',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(
          seedColor: const Color(0xFFFFD700), // Gold seed
          brightness: Brightness.dark,
          surface: const Color(0xFF0F172A), // Dark slate
        ),
        useMaterial3: true,
      ),
      home: const SplashScreen(),
    );
  }
}
