import 'package:flutter/material.dart';
import 'dart:math' as math;
import 'package:shimmer/shimmer.dart';
import 'home_screen.dart';
import 'main.dart';

class SplashScreen extends StatefulWidget {
  const SplashScreen({super.key});

  @override
  State<SplashScreen> createState() => _SplashScreenState();
}

class _SplashScreenState extends State<SplashScreen> with TickerProviderStateMixin {
  late AnimationController _cardController;
  late Animation<double> _cardRotation;
  late Animation<double> _cardScale;
  late Animation<Offset> _cardSlide;
  
  late AnimationController _textController;
  late Animation<double> _textFade;
  late Animation<double> _textScale;

  late AnimationController _byNihalController;
  late Animation<double> _byNihalFade;
  late Animation<Offset> _byNihalSlide;

  late AnimationController _hideController;
  late Animation<double> _hideFade;

  @override
  void initState() {
    super.initState();

    _cardController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 2000),
    );

    // Spin multiple times
    _cardRotation = Tween<double>(begin: 0, end: 5 * math.pi).animate(
      CurvedAnimation(parent: _cardController, curve: Curves.easeOutCubic),
    );
    
    // Scale up from small
    _cardScale = Tween<double>(begin: 0.0, end: 1.2).animate(
      CurvedAnimation(parent: _cardController, curve: const Interval(0.0, 0.7, curve: Curves.easeOutBack)),
    );
    
    // Slide up slightly at the end of the card animation to make room for text
    _cardSlide = Tween<Offset>(begin: Offset.zero, end: const Offset(0, -0.3)).animate(
      CurvedAnimation(parent: _cardController, curve: const Interval(0.6, 1.0, curve: Curves.easeInOutCubic)),
    );

    _textController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 1200),
    );

    _textFade = Tween<double>(begin: 0, end: 1).animate(
      CurvedAnimation(parent: _textController, curve: const Interval(0.0, 0.8, curve: Curves.easeIn)),
    );
    _textScale = Tween<double>(begin: 0.6, end: 1.0).animate(
      CurvedAnimation(parent: _textController, curve: Curves.easeOutBack),
    );

    _byNihalController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 800),
    );
    _byNihalFade = Tween<double>(begin: 0, end: 1).animate(
      CurvedAnimation(parent: _byNihalController, curve: Curves.easeIn),
    );
    _byNihalSlide = Tween<Offset>(begin: const Offset(0, 0.5), end: Offset.zero).animate(
      CurvedAnimation(parent: _byNihalController, curve: Curves.easeOutCubic),
    );

    _hideController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 500),
    );
    _hideFade = Tween<double>(begin: 1.0, end: 0.0).animate(
      CurvedAnimation(parent: _hideController, curve: Curves.easeOut),
    );

    _startAnimation();
  }

  Future<void> _startAnimation() async {
    AudioManager.playIntro();
    await Future.delayed(const Duration(milliseconds: 300));

    await _cardController.forward();

    await _textController.forward();

    // Slide and fade in "by nihal"
    await _byNihalController.forward();

    await Future.delayed(const Duration(milliseconds: 800));
    
    // Hide logo and "by nihal"
    await _hideController.forward();

    if (mounted) {
      Navigator.of(context).pushReplacement(
        PageRouteBuilder(
          transitionDuration: const Duration(milliseconds: 1000),
          pageBuilder: (_, __, ___) => const HomeScreen(),
          transitionsBuilder: (_, animation, __, child) {
            return FadeTransition(
              opacity: animation,
              child: child,
            );
          },
        ),
      );
    }
  }

  @override
  void dispose() {
    _cardController.dispose();
    _textController.dispose();
    _byNihalController.dispose();
    _hideController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      // Deep elegant casino green/blue dark background
      backgroundColor: const Color(0xFF0B1319), 
      body: Center(
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            FadeTransition(
              opacity: _hideFade,
              child: SlideTransition(
                position: _cardSlide,
                child: AnimatedBuilder(
                  animation: _cardController,
                  builder: (context, child) {
                    // Determine if the back of the card should be shown during 3D rotation
                    // Rotations are in radians. 
                    final rotationMod = _cardRotation.value % (2 * math.pi);
                    final isBack = rotationMod > math.pi / 2 && rotationMod < 3 * math.pi / 2;
                    
                    return Transform(
                      transform: Matrix4.identity()
                        ..setEntry(3, 2, 0.001) // Add perspective
                        ..rotateY(_cardRotation.value)
                        ..scale(_cardScale.value),
                      alignment: Alignment.center,
                      child: isBack ? _buildCardBack() : _buildCardFront(),
                    );
                  },
                ),
              ),
            ),
            const SizedBox(height: 20),
            AnimatedBuilder(
              animation: _textController,
              builder: (context, child) {
                return FadeTransition(
                  opacity: _textFade,
                  child: ScaleTransition(
                    scale: _textScale,
                    child: Column(
                      children: [
                        Hero(
                          tag: 'app_title',
                          child: Material(
                            type: MaterialType.transparency,
                            child: FittedBox(
                              fit: BoxFit.scaleDown,
                              child: Shimmer.fromColors(
                                baseColor: const Color(0xFFFFD700), // Gold
                                highlightColor: Colors.white,
                                child: const Text(
                                  'FIVE CARD RUMMY',
                                  textAlign: TextAlign.center,
                                  style: TextStyle(
                                    fontSize: 26,
                                    fontWeight: FontWeight.w900,
                                    letterSpacing: 4.0,
                                  ),
                                ),
                              ),
                            ),
                          ),
                        ),
                        const SizedBox(height: 20),
                        FadeTransition(
                          opacity: _hideFade,
                          child: FadeTransition(
                            opacity: _byNihalFade,
                            child: SlideTransition(
                              position: _byNihalSlide,
                              child: Shimmer.fromColors(
                                baseColor: const Color(0xFFFFD700), // Gold
                                highlightColor: Colors.white,
                                child: const Text(
                                  'BY NIHAL',
                                  style: TextStyle(
                                    fontSize: 18,
                                    fontWeight: FontWeight.bold,
                                    letterSpacing: 4.0,
                                  ),
                                ),
                              ),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                );
              }
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildCardFront() {
    return Container(
      width: 130,
      height: 190,
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(12),
        boxShadow: [
          BoxShadow(
            color: Colors.black.withOpacity(0.6),
            blurRadius: 25,
            spreadRadius: 5,
            offset: const Offset(0, 15),
          ),
          BoxShadow(
            color: Colors.amber.withOpacity(0.15),
            blurRadius: 40,
            spreadRadius: 10,
          ),
        ],
      ),
      child: Stack(
        children: [
          // Detailed inner border
          Positioned.fill(
            child: Padding(
              padding: const EdgeInsets.all(6.0),
              child: Container(
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(6),
                  border: Border.all(color: Colors.red.withOpacity(0.3), width: 1),
                ),
              ),
            ),
          ),
          // Top left
          Positioned(
            top: 12,
            left: 12,
            child: Column(
              children: [
                Text('A', style: TextStyle(fontSize: 24, fontWeight: FontWeight.bold, color: Colors.red[800], height: 1.0)),
                const SizedBox(height: 2),
                Icon(Icons.favorite, color: Colors.red[800], size: 18),
              ],
            ),
          ),
          // Center suit
          Center(
            child: Container(
              padding: const EdgeInsets.all(16),
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                gradient: RadialGradient(
                  colors: [Colors.red.withOpacity(0.1), Colors.transparent],
                ),
              ),
              child: Icon(Icons.favorite, color: Colors.red[800], size: 70),
            ),
          ),
          // Bottom right
          Positioned(
            bottom: 12,
            right: 12,
            child: Transform.rotate(
              angle: math.pi,
              child: Column(
                children: [
                  Text('A', style: TextStyle(fontSize: 24, fontWeight: FontWeight.bold, color: Colors.red[800], height: 1.0)),
                  const SizedBox(height: 2),
                  Icon(Icons.favorite, color: Colors.red[800], size: 18),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildCardBack() {
    return Container(
      width: 130,
      height: 190,
      decoration: BoxDecoration(
        color: const Color(0xFF1E293B),
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: const Color(0xFFFFD700), width: 2), // Gold border
        boxShadow: [
          BoxShadow(
            color: Colors.black.withOpacity(0.6),
            blurRadius: 25,
            spreadRadius: 5,
            offset: const Offset(0, 15),
          ),
        ],
      ),
      child: ClipRRect(
        borderRadius: BorderRadius.circular(10),
        child: Image.asset(
          'assets/joker_logo.jpg',
          fit: BoxFit.cover,
        ),
      ),
    );
  }
}
