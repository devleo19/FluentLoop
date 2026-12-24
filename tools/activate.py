"""Activate 30 days of Premium after you confirm a payment.

pip install firebase-admin
GOOGLE_APPLICATION_CREDENTIALS=/path/to/key.json python activate.py <uid>
"""
import sys
from datetime import datetime, timedelta, timezone

import firebase_admin
from firebase_admin import firestore

DATABASE_ID = "ai-studio-android-fluentlo-816d5525-af59-49f8-8922-c71c04b5a6f5"


def activate(uid: str) -> None:
    db = firestore.client(database_id=DATABASE_ID)
    now = datetime.now(timezone.utc)
    db.collection("users").document(uid).update({
        "subscriptionTier": "PREMIUM",
        "subscriptionStartedAt": now,
        "subscriptionEndsAt": now + timedelta(days=30),
        "updatedAt": now,
    })


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("usage: python activate.py <uid>")
    firebase_admin.initialize_app()
    activate(sys.argv[1])
    print("Premium active for 30 days.")
