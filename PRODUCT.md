# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users
Friends, flatmates and trip groups in India splitting costs in rupees. They add expenses one-handed and in a hurry, on mid-range Android phones with patchy internet. (From the brief.)

## Product Purpose
Answers two questions fast: "Do I owe or am I owed, how much, and to whom?" and "Can I add this expense in a few seconds?" Success means correct balances to the paisa, a simple expense in three interactions, and nothing lost offline. (From the brief; success wording inferred, see docs/design/context-xpensesplitter.md.)

## Positioning
A small, free, offline-first splitter that settles through the UPI apps people already use, without processing payments itself. (Inferred from the brief.)

## Operating Context
Used at counters, in cabs and on trips; settled outside the app over UPI (GPay, PhonePe, Paytm, BHIM) or cash. Groups of 2–12 people. (Group size inferred.)

## Capabilities and Constraints
Email/password and Google sign-in; groups with invite codes and QR; expenses split equally, by amounts, percentages or shares, with one or more payers; settle-up suggestions and recorded payments; UPI deep links; profile with optional UPI ID; theme choice; Firestore offline cache. Firebase on the free plan (no Cloud Functions). Out of scope: notifications, receipt scanning, recurring expenses, multiple currencies, charts.

## Brand Commitments
Name: XpenseSplitter. Voice: clear, calm, friendly; never shames people about owing money. Plain, specific wording; buttons say what they do. No default purple Material theme, gradient washes, glassmorphism, emoji as icons, cards inside cards, or everything in a rounded box. (From the brief.)

## Evidence on Hand
No user research, testimonials or usage data. Nothing of that kind is to be fabricated.

## Product Principles
- The number answers the question: amounts are the most prominent thing on any screen that has one.
- Never block on the network for something that can happen locally.
- Money is a fact, not a judgement.
- The common case is the default; the advanced case is one step away.

## Accessibility & Inclusion
48dp touch targets, WCAG AA contrast, TalkBack labels, layouts that survive 200% font size, owed/owing shown in words or signs as well as colour, reduced-motion respected. (From the brief.)
