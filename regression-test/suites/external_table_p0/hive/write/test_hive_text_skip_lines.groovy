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

suite("test_hive_text_skip_lines", "p0,external,hive,external_docker,external_docker_hive") {
    if (!"true".equalsIgnoreCase(context.config.otherConfigs.get("enableHiveTest"))) {
        logger.info("disable Hive test.")
        return
    }

    for (String hivePrefix : ["hive2", "hive3"]) {
        setHivePrefix(hivePrefix)
        def hmsPort = context.config.otherConfigs.get(hivePrefix + "HmsPort")
        def hdfsPort = context.config.otherConfigs.get(hivePrefix + "HdfsPort")
        def host = context.config.otherConfigs.get("externalEnvIp")
        def catalog = "test_${hivePrefix}_text_skip_lines"
        sql """DROP CATALOG IF EXISTS ${catalog}"""
        sql """CREATE CATALOG ${catalog} PROPERTIES (
            'type'='hms',
            'hive.metastore.uris'='thrift://${host}:${hmsPort}',
            'fs.defaultFS'='hdfs://${host}:${hdfsPort}'
        )"""
        sql """USE `${catalog}`.`write_test`"""
        hive_docker """USE write_test"""

        hive_docker """DROP TABLE IF EXISTS hive_skip_header"""
        hive_docker """CREATE TABLE hive_skip_header (v STRING) STORED AS TEXTFILE
                       TBLPROPERTIES ('skip.header.line.count'='1')"""
        hive_docker """DROP TABLE IF EXISTS hive_skip_footer"""
        hive_docker """CREATE TABLE hive_skip_footer (v STRING) PARTITIONED BY (p STRING)
                       STORED AS TEXTFILE TBLPROPERTIES ('skip.footer.line.count'='0')"""
        hive_docker """ALTER TABLE hive_skip_footer ADD PARTITION (p='existing')"""
        hive_docker """INSERT INTO TABLE hive_skip_footer PARTITION (p='existing') SELECT 'original'"""
        hive_docker """ALTER TABLE hive_skip_footer SET TBLPROPERTIES ('skip.footer.line.count'='1')"""
        hive_docker """DROP TABLE IF EXISTS hive_skip_orc"""
        hive_docker """CREATE TABLE hive_skip_orc (v STRING) STORED AS ORC
                       TBLPROPERTIES ('skip.header.line.count'='1', 'skip.footer.line.count'='1')"""
        hive_docker """DROP TABLE IF EXISTS hive_skip_mixed"""
        hive_docker """CREATE TABLE hive_skip_mixed (v STRING) PARTITIONED BY (p STRING)
                       STORED AS PARQUET TBLPROPERTIES ('skip.header.line.count'='1')"""
        hive_docker """ALTER TABLE hive_skip_mixed ADD PARTITION (p='txt')"""
        hive_docker """ALTER TABLE hive_skip_mixed PARTITION (p='txt') SET FILEFORMAT TEXTFILE"""
        sql """REFRESH CATALOG ${catalog}"""

        test {
            sql """INSERT INTO hive_skip_header VALUES ('only row')"""
            exception "skip.header.line.count"
        }
        test {
            sql """INSERT INTO hive_skip_footer VALUES ('new row', 'new')"""
            exception "skip.footer.line.count"
        }
        test {
            sql """INSERT INTO hive_skip_footer VALUES ('append', 'existing')"""
            exception "skip.footer.line.count"
        }
        test {
            sql """INSERT OVERWRITE TABLE hive_skip_footer SELECT 'replace', 'existing'"""
            exception "skip.footer.line.count"
        }
        sql """INSERT INTO hive_skip_orc VALUES ('orc')"""

        // APPEND uses the existing partition's format. An untouched TEXT partition must
        // not prevent a new Parquet partition from being written.
        sql """INSERT INTO hive_skip_mixed VALUES ('parquet', 'new')"""
        test {
            sql """INSERT INTO hive_skip_mixed VALUES ('text', 'txt')"""
            exception "skip.header.line.count"
        }
        test {
            sql """INSERT INTO hive_skip_mixed VALUES ('staged', 'sibling'), ('rejected', 'txt')"""
            exception "skip.header.line.count"
        }
        hive_docker """ALTER TABLE hive_skip_header SET TBLPROPERTIES ('skip.header.line.count'='0')"""
        hive_docker """ALTER TABLE hive_skip_footer SET TBLPROPERTIES ('skip.footer.line.count'='0')"""
        sql """REFRESH CATALOG ${catalog}"""
        order_qt_mixed_partitions """SHOW PARTITIONS FROM hive_skip_mixed"""
        sql """INSERT INTO hive_skip_header VALUES ('no skip')"""
        // Read with Hive after disabling skips so a stray row or a truncated overwrite is visible.
        hive_docker """SELECT assert_true(count(*) = 1 AND count(IF(v = 'no skip', 1, NULL)) = 1)
                       FROM hive_skip_header"""
        hive_docker """SELECT assert_true(count(*) = 1 AND count(IF(p = 'existing' AND v = 'original', 1, NULL)) = 1)
                       FROM hive_skip_footer"""
        sql """DROP CATALOG IF EXISTS ${catalog}"""
    }
}
