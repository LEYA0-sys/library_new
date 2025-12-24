"""
离线协同过滤训练脚本（示例）

说明：此脚本连接项目的 MySQL 数据库，从 `user_event` 表读取交互（如 view/borrow），
基于 implicit 库训练一个简单的 ALS 模型，输出每个用户的 top-N 推荐到本地文件 `recommendations.csv`。

使用方法（本机运行）：
1. 创建并激活 Python 虚拟环境
   python -m venv .venv
   .\.venv\Scripts\Activate.ps1
2. 安装依赖：
   pip install pandas sqlalchemy pymysql implicit
3. 修改下方 `DATABASE_URI` 为你的数据库连接
4. 运行： python train_als.py
"""

import os
import pandas as pd
from sqlalchemy import create_engine
import scipy.sparse as sparse
import implicit

# 配置：请修改为你的 MySQL 连接
DATABASE_URI = os.environ.get('RECOMM_DB_URI', 'mysql+pymysql://root:password@localhost:3306/library')

def load_events(engine):
    # 读取 user_event 中的有效交互（演示：把 view/borrow 视为正反馈）
    sql = "SELECT user_id, book_id, event_type FROM user_event WHERE user_id IS NOT NULL AND book_id IS NOT NULL"
    df = pd.read_sql(sql, engine)
    # 过滤无效
    df = df[df['event_type'].isin(['view_book','borrow','click_recommend','rate'])]
    return df

def build_interaction_matrix(df):
    # map ids to indices
    user_ids = df['user_id'].unique().tolist()
    item_ids = df['book_id'].unique().tolist()
    user_map = {u:i for i,u in enumerate(user_ids)}
    item_map = {i:j for j,i in enumerate(item_ids)}

    rows = df['user_id'].map(user_map)
    cols = df['book_id'].map(item_map)
    data = [1]*len(df)
    mat = sparse.coo_matrix((data, (rows, cols)), shape=(len(user_ids), len(item_ids)))
    return mat.tocsr(), user_ids, item_ids

def train_als(interactions):
    # 使用 implicit 库训练 ALS（演示默认参数）
    model = implicit.als.AlternatingLeastSquares(factors=64, regularization=0.01, iterations=15)
    # implicit expects item-user matrix
    item_user = interactions.T.tocsr()
    model.fit(item_user)
    return model

def generate_recommendations(model, interactions, user_ids, item_ids, N=10):
    recs = {}
    for u_index, user in enumerate(user_ids):
        recommendations = model.recommend(u_index, interactions, N=N)
        rec_item_indices = [item for item, score in recommendations]
        rec_item_ids = [item_ids[i] for i in rec_item_indices]
        recs[user] = rec_item_ids
    return recs

def main():
    engine = create_engine(DATABASE_URI)
    df = load_events(engine)
    if df.empty:
        print('No events found.')
        return

    interactions, user_ids, item_ids = build_interaction_matrix(df)
    model = train_als(interactions)
    recs = generate_recommendations(model, interactions, user_ids, item_ids, N=10)

    # 输出 CSV：user_id,rec1,rec2,...
    rows = []
    for u, items in recs.items():
        rows.append([u] + items)
    out = pd.DataFrame(rows)
    out.to_csv('recommendations.csv', index=False, header=False)
    print('Saved recommendations.csv')

if __name__ == '__main__':
    main()
