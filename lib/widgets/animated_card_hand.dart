import 'package:flutter/material.dart';
import 'dart:math' as math;
import 'package:audioplayers/audioplayers.dart';

class AnimatedCardHand extends StatefulWidget {
  final int cardCount;

  const AnimatedCardHand({super.key, required this.cardCount});

  @override
  State<AnimatedCardHand> createState() => _AnimatedCardHandState();
}

class _AnimatedCardHandState extends State<AnimatedCardHand> with SingleTickerProviderStateMixin {
  late AnimationController _controller;

  @override
  void initState() {
    super.initState();
    final isFiveCards = widget.cardCount <= 5;
    final animDuration = isFiveCards ? const Duration(milliseconds: 1000) : const Duration(milliseconds: 2000);
    _controller = AnimationController(
      vsync: this,
      duration: animDuration,
    );
    
    // Start animation automatically after a tiny delay
    Future.delayed(const Duration(milliseconds: 200), () {
      if (mounted) {
        _controller.forward();
      }
    });
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: 220,
      width: double.infinity,
      child: Stack(
        alignment: Alignment.center,
        children: List.generate(widget.cardCount, (index) {
          // Normalize index between -1.0 and 1.0 for the fan spread
          final double normalizedIndex = widget.cardCount > 1 
              ? (index / (widget.cardCount - 1)) * 2 - 1 
              : 0; 
              
          // Wider angle for more cards
          final double maxAngle = widget.cardCount > 8 ? math.pi / 3.0 : math.pi / 5.0;
          final double angle = normalizedIndex * maxAngle;
          
          // Cards spread horizontally a bit
          final double horizontalSpread = widget.cardCount > 8 ? 140.0 : 80.0;
          final double horizontalOffset = normalizedIndex * horizontalSpread;
          
          // Cards drop vertically on the edges to create an arc
          final double verticalDrop = widget.cardCount > 8 ? 60.0 : 25.0;
          final double verticalOffset = math.pow(normalizedIndex.abs(), 2) * verticalDrop;

          // Staggered animation based on index
          final double start = (index / widget.cardCount) * 0.5; // Starts between 0.0 and 0.5
          final double end = start + 0.5; // Ends between 0.5 and 1.0
          
          final Animation<double> cardAnimation = CurvedAnimation(
            parent: _controller,
            curve: Interval(start, end, curve: Curves.easeOutBack),
          );

          return AnimatedBuilder(
            animation: cardAnimation,
            builder: (context, child) {
              // Move from off-screen bottom to final fanned position
              final currentVertical = (1.0 - cardAnimation.value) * 300 + verticalOffset * cardAnimation.value;
              final currentHorizontal = horizontalOffset * cardAnimation.value;
              final currentAngle = angle * cardAnimation.value;
              
              return Transform.translate(
                offset: Offset(currentHorizontal, currentVertical + 30),
                child: Transform.rotate(
                  angle: currentAngle,
                  alignment: Alignment.bottomCenter,
                  child: Opacity(
                    opacity: cardAnimation.value.clamp(0.0, 1.0),
                    child: child,
                  ),
                ),
              );
            },
            child: _buildCard(index),
          );
        }),
      ),
    );
  }

  Widget _buildCard(int index) {
    // Generate some random-looking but deterministic cards
    final List<String> values = ['A', 'K', 'Q', 'J', '10', '9', '8', '7', '6', '5', '4', '3', '2'];
    // Suits approximations: Hearts, Spades(spa), Diamonds(lens), Clubs(eco)
    final List<IconData> suits = [Icons.favorite, Icons.spa, Icons.lens, Icons.eco];
    final List<Color> suitColors = [Colors.red[800]!, Colors.black87, Colors.red[800]!, Colors.black87];
    
    // Mix up the order based on index so it looks like a real hand
    final int valueIdx = (index * 3 + 1) % values.length;
    final int suitIdx = (index * 2) % suits.length;
    
    final String value = values[valueIdx];
    final IconData suit = suits[suitIdx];
    final Color color = suitColors[suitIdx];

    return Container(
      width: 70,
      height: 105,
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(6),
        boxShadow: [
          BoxShadow(
            color: Colors.black.withOpacity(0.35),
            blurRadius: 10,
            spreadRadius: -1,
            offset: const Offset(-3, 5),
          ),
        ],
        border: Border.all(color: Colors.grey.shade300, width: 0.5),
      ),
      child: Stack(
        children: [
          // Inner border for a classic playing card look
          Positioned.fill(
            child: Padding(
              padding: const EdgeInsets.all(4.0),
              child: Container(
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(4),
                  border: Border.all(color: color.withOpacity(0.2), width: 1),
                ),
              ),
            ),
          ),
          Positioned(
            top: 4,
            left: 4,
            child: Column(
              children: [
                Text(value, style: TextStyle(fontSize: 13, fontWeight: FontWeight.w900, color: color, height: 1.0)),
                Icon(suit, color: color, size: 12),
              ],
            ),
          ),
          Center(
            child: Column(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                Icon(suit, color: color.withOpacity(0.15), size: 30),
              ],
            ),
          ),
          Center(
            child: Text(value, style: TextStyle(fontSize: 22, fontWeight: FontWeight.bold, color: color)),
          ),
          Positioned(
            bottom: 4,
            right: 4,
            child: Transform.rotate(
              angle: math.pi,
              child: Column(
                children: [
                  Text(value, style: TextStyle(fontSize: 13, fontWeight: FontWeight.w900, color: color, height: 1.0)),
                  Icon(suit, color: color, size: 12),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}
