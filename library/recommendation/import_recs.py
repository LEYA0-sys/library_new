"""
Import recommendations.csv into MySQL `recommendation_cache` table.

Expect `recommendations.csv` where each row: user_id,rec1,rec2,rec3,...

Usage:
  - Create and activate virtualenv
  - pip install pandas sqlalchemy pymysql
  - Set RECOMM_DB_URI env var, e.g.: mysql+pymysql://root:pwd@localhost:3306/library
  - python import_recs.py recommendations.csv
"""
import sys
import os
import pandas as pd
from sqlalchemy import create_engine, text
from datetime import datetime

def main():
    if len(sys.argv) < 2:
        print('Usage: python import_recs.py recommendations.csv')
        return
    csv_path = sys.argv[1]
    db_uri = os.environ.get('RECOMM_DB_URI', 'mysql+pymysql://root:password@localhost:3306/library')
    engine = create_engine(db_uri)
    df = pd.read_csv(csv_path, header=None)
    # iterate rows
    with engine.begin() as conn:
        for index, row in df.iterrows():
            user_id = int(row[0])
            recs = []
            for v in row[1:]:
                if pd.isna(v):
                    continue
                try:
                    recs.append(str(int(v)))
                except:
                    recs.append(str(v))
            book_ids = ','.join(recs)
            updated_at = datetime.now().isoformat(sep=' ', timespec='seconds')
            # upsert into recommendation_cache
            sql = text('''
            INSERT INTO recommendation_cache (user_id, context, book_ids, updated_at)
            VALUES (:user_id, :context, :book_ids, :updated_at)
            ON DUPLICATE KEY UPDATE book_ids = :book_ids, updated_at = :updated_at
            ''')
            conn.execute(sql, {'user_id': user_id, 'context': 'home', 'book_ids': book_ids, 'updated_at': updated_at})
            print(f'Imported user {user_id} -> {book_ids}')

if __name__ == '__main__':
    main()
