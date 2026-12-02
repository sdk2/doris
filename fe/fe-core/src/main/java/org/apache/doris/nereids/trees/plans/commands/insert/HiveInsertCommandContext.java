// Licensed to the Apache Software Foundation (ASF) under one
// or more contributor license agreements.  See the NOTICE file
// distributed with this work for additional information
// regarding copyright ownership.  The ASF licenses this file
// to you under the Apache License, Version 2.0 (the
// "License"); you may not use this file except in compliance
// with the License.  You may obtain a copy of the License at
//
//   http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing,
// software distributed under the License is distributed on an
// "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
// KIND, either express or implied.  See the License for the
// specific language governing permissions and limitations
// under the License.

package org.apache.doris.nereids.trees.plans.commands.insert;

import org.apache.doris.thrift.TFileType;

import java.util.Map;

/**
 * For Hive Table
 */
public class HiveInsertCommandContext extends BaseExternalTableInsertCommandContext {
    private String writePath;
    private String queryId;
    private TFileType fileType;
    // Static partition values extracted from the PARTITION clause of the insert, keyed by the
    // partition column name as written by the user (case-insensitive consumers required), e.g.
    // PARTITION(p_date='20261019'). {@code null} means not extracted; empty means the clause
    // carried no literal values. Used by HiveTableSink to load only the partitions written here.
    private Map<String, String> staticPartitionSpec;

    public String getWritePath() {
        return writePath;
    }

    public void setWritePath(String writePath) {
        this.writePath = writePath;
    }

    public String getQueryId() {
        return queryId;
    }

    public void setQueryId(String queryId) {
        this.queryId = queryId;
    }

    public TFileType getFileType() {
        return fileType;
    }

    public void setFileType(TFileType fileType) {
        this.fileType = fileType;
    }

    public Map<String, String> getStaticPartitionSpec() {
        return staticPartitionSpec;
    }

    public void setStaticPartitionSpec(Map<String, String> staticPartitionSpec) {
        this.staticPartitionSpec = staticPartitionSpec;
    }
}
